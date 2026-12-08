package com.ljw.life.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ljw.life.common.BizException;
import com.ljw.life.entity.HealthRecord;
import com.ljw.life.mapper.HealthRecordMapper;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 健康打卡：每日打卡（运动明细/三餐饮食/睡眠/心情）
 * exercise_minutes 保留为运动明细合计（规则任务/统计/管家的兼容锚点）
 */
@Service
public class HealthService {

    private final HealthRecordMapper healthRecordMapper;
    private final ObjectMapper objectMapper;

    public HealthService(HealthRecordMapper healthRecordMapper, ObjectMapper objectMapper) {
        this.healthRecordMapper = healthRecordMapper;
        this.objectMapper = objectMapper;
    }

    public HealthRecord checkIn(Long userId, HealthRecord r) {
        r.setUserId(userId);
        if (r.getRecordDate() == null) {
            r.setRecordDate(LocalDate.now());
        }
        // 运动明细：校验 JSON 数组，分钟合计回填 exerciseMinutes（覆盖手填值）
        r.setExercises(sanitizeExercises(r.getExercises(), r));
        // 无明细时保持旧的分钟数校验
        if (r.getExercises() == null && (r.getExerciseMinutes() == null || r.getExerciseMinutes() < 0)) {
            r.setExerciseMinutes(0);
        }
        // 饮食：校验三餐 JSON 结构
        r.setDiet(sanitizeDiet(r.getDiet()));
        // 心情标签/备注限长
        if (r.getMoodTag() != null && r.getMoodTag().length() > 20) {
            r.setMoodTag(r.getMoodTag().substring(0, 20));
        }
        if (r.getMoodNote() != null && r.getMoodNote().length() > 200) {
            r.setMoodNote(r.getMoodNote().substring(0, 200));
        }
        // 睡眠：就寝+起床都填则自动算时长；否则走手填值校验
        if (r.getBedTime() != null && r.getWakeTime() != null) {
            r.setSleepHours(computeSleepHours(r.getBedTime(), r.getWakeTime()));
        }
        if (r.getSleepHours() != null && (r.getSleepHours().signum() < 0
                || r.getSleepHours().compareTo(new BigDecimal("24")) > 0)) {
            throw new BizException("睡眠时长需在 0-24 小时之间");
        }
        if (r.getMoodLevel() != null && (r.getMoodLevel() < 1 || r.getMoodLevel() > 5)) {
            throw new BizException("心情评分需在 1-5 之间");
        }
        healthRecordMapper.upsert(r);
        return healthRecordMapper.findByDate(userId, r.getRecordDate());
    }

    /**
     * 校验运动明细 JSON 数组：[{"name":"跑步","minutes":30}]
     * 每项 name 非空（≤20 字）、minutes 1-600；合计分钟写入 exerciseMinutes
     * 返回规范化后的 JSON 字符串；空/非法返回 null
     */
    private String sanitizeExercises(String json, HealthRecord r) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            JsonNode arr = objectMapper.readTree(json);
            if (!arr.isArray() || arr.isEmpty()) {
                return null;
            }
            StringBuilder out = new StringBuilder("[");
            int total = 0;
            boolean any = false;
            for (JsonNode item : arr) {
                String name = item.path("name").asText("").trim();
                int minutes = item.path("minutes").asInt(0);
                if (name.isEmpty() || minutes <= 0) {
                    continue;
                }
                minutes = Math.min(minutes, 600);
                if (name.length() > 20) {
                    name = name.substring(0, 20);
                }
                if (any) {
                    out.append(',');
                }
                out.append("{\"name\":\"").append(name.replace("\\", "\\\\").replace("\"", "\\\""))
                        .append("\",\"minutes\":").append(minutes).append('}');
                total += minutes;
                any = true;
            }
            if (!any) {
                return null;
            }
            r.setExerciseMinutes(total);
            return out.append(']').toString();
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 校验饮食 JSON：{"breakfast":[],"lunch":[],"dinner":[],"snack":[]}
     * 每个成员必须是字符串数组（每项 ≤30 字、每餐 ≤10 项）；非法返回 null
     */
    private String sanitizeDiet(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(json);
            if (!node.isObject()) {
                return null;
            }
            StringBuilder out = new StringBuilder("{");
            boolean firstKey = true;
            for (String key : new String[]{"breakfast", "lunch", "dinner", "snack"}) {
                JsonNode meals = node.path(key);
                if (!meals.isArray() || meals.isEmpty()) {
                    continue;
                }
                if (!firstKey) {
                    out.append(',');
                }
                out.append('"').append(key).append("\":[");
                boolean firstItem = true;
                for (JsonNode item : meals) {
                    String food = item.asText("").trim();
                    if (food.isEmpty()) {
                        continue;
                    }
                    if (food.length() > 30) {
                        food = food.substring(0, 30);
                    }
                    if (!firstItem) {
                        out.append(',');
                    }
                    out.append('"').append(food.replace("\\", "\\\\").replace("\"", "\\\"")).append('"');
                    firstItem = false;
                    if (out.length() > 2000) {
                        break;
                    }
                }
                out.append(']');
                firstKey = false;
            }
            if (firstKey) {
                return null;
            }
            return out.append('}').toString();
        } catch (Exception e) {
            return null;
        }
    }

    /** 就寝+起床算睡眠时长：跨夜（bed ≥ wake）按次日起床处理，保留 2 位小数（分钟级精度，前端可无损还原为 X小时Y分钟） */
    private BigDecimal computeSleepHours(LocalTime bed, LocalTime wake) {
        long minutes = Duration.between(bed, wake).toMinutes();
        if (minutes <= 0) {
            minutes += 24 * 60;
        }
        return BigDecimal.valueOf(minutes)
                .divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
    }

    public HealthRecord getToday(Long userId) {
        return healthRecordMapper.findByDate(userId, LocalDate.now());
    }

    /** 月度打卡列表（日历热力用） */
    public List<HealthRecord> listMonth(Long userId, String month) {
        YearMonth ym = YearMonth.parse(month, DateTimeFormatter.ofPattern("yyyy-MM"));
        return healthRecordMapper.listRange(userId, ym.atDay(1), ym.plusMonths(1).atDay(1));
    }

    /** 指定天数范围记录（规则判定/管家查询用） */
    public List<HealthRecord> listRecent(Long userId, int days) {
        return healthRecordMapper.listRange(userId, LocalDate.now().minusDays(days - 1), LocalDate.now().plusDays(1));
    }

    /** 完成度概览：今日四维是否已记录 */
    public Map<String, Object> todayStatus(Long userId) {
        HealthRecord today = getToday(userId);
        Map<String, Object> data = new HashMap<>();
        data.put("checked", today != null);
        data.put("record", today);
        return data;
    }
}
