package com.ljw.life.task;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ljw.life.entity.HealthRecord;
import com.ljw.life.entity.User;
import com.ljw.life.mapper.HealthRecordMapper;
import com.ljw.life.mapper.UserMapper;
import com.ljw.life.service.NotificationService;
import com.ljw.life.service.PolishService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 健康规律智能提醒任务：每日 21:30 与预算超支提醒合并集中推送。
 * 规则判定（阈值来自用户设置，可配置）：
 *  - 连续 N 天睡眠不足阈值小时数
 *  - 超过 N 天未运动
 *  - 连续 N 天心情低于等于阈值
 * 事实数据交管家润色个性化文案，失败降级模板；每类当日只提醒一次（Redis 天级去重）。
 */
@Slf4j
@Component
public class HealthRuleTask {

    private final HealthRecordMapper healthRecordMapper;
    private final UserMapper userMapper;
    private final NotificationService notificationService;
    private final PolishService polishService;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public HealthRuleTask(HealthRecordMapper healthRecordMapper, UserMapper userMapper,
                          NotificationService notificationService, PolishService polishService,
                          StringRedisTemplate redisTemplate) {
        this.healthRecordMapper = healthRecordMapper;
        this.userMapper = userMapper;
        this.notificationService = notificationService;
        this.polishService = polishService;
        this.redisTemplate = redisTemplate;
    }

    @Scheduled(cron = "0 30 21 * * ?")
    public void checkHealthRules() {
        List<Long> users = healthRecordMapper.listActiveUsers(LocalDate.now().minusDays(30));
        for (Long userId : users) {
            try {
                checkUser(userId);
            } catch (Exception e) {
                log.warn("health rule check failed userId={}: {}", userId, e.getMessage());
            }
        }
        if (!users.isEmpty()) {
            log.info("health rule check scanned {} users", users.size());
        }
    }

    private void checkUser(Long userId) {
        Map<String, Object> thresholds = loadThresholds(userId);
        int sleepMin = intOf(thresholds.get("sleep_min"), 6);
        int sleepDays = intOf(thresholds.get("sleep_days"), 3);
        int exerciseGap = intOf(thresholds.get("exercise_gap_days"), 5);
        int moodMin = intOf(thresholds.get("mood_min"), 2);
        int moodDays = intOf(thresholds.get("mood_days"), 3);

        List<HealthRecord> recent = healthRecordMapper.listRange(
                userId, LocalDate.now().minusDays(29), LocalDate.now().plusDays(1));

        checkSleep(userId, recent, sleepMin, sleepDays);
        checkExercise(userId, recent, exerciseGap);
        checkMood(userId, recent, moodMin, moodDays);
    }

    /** 连续 N 天睡眠不足（按日期倒序的最近连续段） */
    private void checkSleep(Long userId, List<HealthRecord> recent, int sleepMin, int sleepDays) {
        int streak = 0;
        LocalDate prev = null;
        for (HealthRecord r : recent) {
            if (r.getSleepHours() == null) {
                break;
            }
            if (prev != null && !r.getRecordDate().plusDays(1).equals(prev)) {
                break;
            }
            if (r.getSleepHours().compareTo(BigDecimal.valueOf(sleepMin)) < 0) {
                streak++;
                prev = r.getRecordDate();
            } else {
                break;
            }
        }
        if (streak >= sleepDays && markToday(userId, "sleep")) {
            String fact = String.format("用户最近连续 %d 天睡眠不足 %d 小时（目标每天至少 %d 小时），睡眠状况持续偏差",
                    streak, sleepMin, sleepMin);
            String content = polishOrFallback(fact,
                    String.format("已连续 %d 天睡眠不足 %d 小时，今晚早点休息", streak, sleepMin));
            notificationService.push(userId, "health_rule", "睡眠规律提醒", content, "butler");
        }
    }

    /** 超过 N 天未运动 */
    private void checkExercise(Long userId, List<HealthRecord> recent, int gapDays) {
        LocalDate today = LocalDate.now();
        LocalDate lastExercise = null;
        for (HealthRecord r : recent) {
            if (r.getExerciseMinutes() != null && r.getExerciseMinutes() > 0) {
                lastExercise = r.getRecordDate();
                break;
            }
        }
        if (lastExercise == null || lastExercise.isBefore(today.minusDays(gapDays))) {
            long days = lastExercise == null ? 30 : lastExercise.until(today).getDays();
            if (markToday(userId, "exercise")) {
                String fact = String.format("用户已经 %d 天没有运动记录（习惯是至少 %d 天运动一次），运动频率偏低",
                        days, gapDays);
                String content = polishOrFallback(fact,
                        String.format("已经 %d 天没运动了，明天抽 30 分钟散散步吧", days));
                notificationService.push(userId, "health_rule", "运动规律提醒", content, "butler");
            }
        }
    }

    /** 连续 N 天心情低落 */
    private void checkMood(Long userId, List<HealthRecord> recent, int moodMin, int moodDays) {
        int streak = 0;
        LocalDate prev = null;
        for (HealthRecord r : recent) {
            if (r.getMoodLevel() == null) {
                break;
            }
            if (prev != null && !r.getRecordDate().plusDays(1).equals(prev)) {
                break;
            }
            if (r.getMoodLevel() <= moodMin) {
                streak++;
                prev = r.getRecordDate();
            } else {
                break;
            }
        }
        if (streak >= moodDays && markToday(userId, "mood")) {
            String fact = String.format("用户最近连续 %d 天心情评分不超过 %d 分（满分 5 分），情绪持续偏低",
                    streak, moodMin);
            String content = polishOrFallback(fact,
                    String.format("最近 %d 天心情都比较低落，多和朋友聊聊天、做点喜欢的事", streak));
            notificationService.push(userId, "health_rule", "情绪规律提醒", content, "butler");
        }
    }

    private String polishOrFallback(String fact, String fallback) {
        String polished = polishService.polish(fact);
        return polished == null ? fallback : polished;
    }

    /** 当日该类提醒未推送过则标记并返回 true */
    private boolean markToday(Long userId, String rule) {
        String key = "health:notified:" + userId + ":" + LocalDate.now() + ":" + rule;
        Boolean first = redisTemplate.opsForValue().setIfAbsent(key, "1", Duration.ofDays(2));
        return Boolean.TRUE.equals(first);
    }

    private Map<String, Object> loadThresholds(Long userId) {
        User user = userMapper.findById(userId);
        if (user == null || user.getPrivacySettings() == null || user.getPrivacySettings().isBlank()) {
            return new HashMap<>();
        }
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> all = objectMapper.readValue(user.getPrivacySettings(), Map.class);
            Object ht = all.get("health_thresholds");
            return ht instanceof Map ? (Map<String, Object>) ht : new HashMap<>();
        } catch (Exception e) {
            return new HashMap<>();
        }
    }

    private int intOf(Object v, int def) {
        if (v instanceof Number n && n.intValue() > 0) {
            return n.intValue();
        }
        return def;
    }
}
