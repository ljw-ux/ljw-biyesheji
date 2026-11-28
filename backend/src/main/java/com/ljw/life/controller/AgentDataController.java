package com.ljw.life.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ljw.life.common.BizException;
import com.ljw.life.common.Result;
import com.ljw.life.entity.ReminderRule;
import com.ljw.life.entity.Schedule;
import com.ljw.life.entity.User;
import com.ljw.life.mapper.HealthRecordMapper;
import com.ljw.life.mapper.ReminderRuleMapper;
import com.ljw.life.mapper.ScheduleMapper;
import com.ljw.life.mapper.UserMapper;
import com.ljw.life.service.StatisticsService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 内部数据接口：供 AI 服务（生活管家 Agent 工具）回调读取真实数据。
 * 使用 X-Service-Token 服务间鉴权，不走 JWT。
 * 隐私管控在数据出口处执行：AI 数据授权（ai_read）未开启的类型返回 403 + 说明，由 Agent 转述。
 */
@Slf4j
@RestController
@RequestMapping("/api/agent")
public class AgentDataController {

    private final String serviceToken;
    private final UserMapper userMapper;
    private final StringRedisTemplate redisTemplate;
    private final StatisticsService statisticsService;
    private final ScheduleMapper scheduleMapper;
    private final HealthRecordMapper healthRecordMapper;
    private final ReminderRuleMapper reminderRuleMapper;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public AgentDataController(@Value("${life.service-token}") String serviceToken,
                               UserMapper userMapper,
                               StringRedisTemplate redisTemplate,
                               StatisticsService statisticsService,
                               ScheduleMapper scheduleMapper,
                               HealthRecordMapper healthRecordMapper,
                               ReminderRuleMapper reminderRuleMapper) {
        this.serviceToken = serviceToken;
        this.userMapper = userMapper;
        this.redisTemplate = redisTemplate;
        this.statisticsService = statisticsService;
        this.scheduleMapper = scheduleMapper;
        this.healthRecordMapper = healthRecordMapper;
        this.reminderRuleMapper = reminderRuleMapper;
    }

    /** 服务探活：验证 DB / Redis / 服务令牌 */
    @GetMapping("/health")
    public Result<Map<String, Object>> health(@RequestHeader("X-Service-Token") String token) {
        checkToken(token);
        Map<String, Object> info = new LinkedHashMap<>();
        try {
            userMapper.findByUsername("__health_check__");
            info.put("db", "up");
        } catch (Exception e) {
            info.put("db", "down: " + e.getMessage());
        }
        try {
            redisTemplate.opsForValue().set("health:ping", "pong", Duration.ofSeconds(10));
            info.put("redis", "pong".equals(redisTemplate.opsForValue().get("health:ping")) ? "up" : "down");
        } catch (Exception e) {
            info.put("redis", "down: " + e.getMessage());
        }
        info.put("ai-caller", "ok");
        return Result.ok(info);
    }

    /** 最近 N 天消费汇总（授权开关：expense） */
    @GetMapping("/data/expense")
    public Result<Map<String, Object>> expense(@RequestHeader("X-Service-Token") String token,
                                               @RequestParam long user_id,
                                               @RequestParam(defaultValue = "7") int days) {
        checkToken(token);
        String denied = aiReadDenied(user_id, "expense", "消费");
        if (denied != null) {
            return Result.error(403, denied);
        }
        LocalDate start = LocalDate.now().minusDays(days - 1L);
        Map<String, Object> overview = statisticsService.overview(user_id, start, LocalDate.now());
        List<Map<String, Object>> categories = statisticsService.expenseCategory(user_id, start, LocalDate.now());
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("days", days);
        data.put("income", overview.get("income"));
        data.put("expense", overview.get("expense"));
        data.put("top_categories", categories.size() > 5 ? categories.subList(0, 5) : categories);
        return Result.ok(data);
    }

    /** 最近 N 天健康打卡记录（授权开关：health） */
    @GetMapping("/data/health")
    public Result<?> healthData(@RequestHeader("X-Service-Token") String token,
                                @RequestParam long user_id,
                                @RequestParam(defaultValue = "7") int days) {
        checkToken(token);
        String denied = aiReadDenied(user_id, "health", "健康");
        if (denied != null) {
            return Result.error(403, denied);
        }
        LocalDate start = LocalDate.now().minusDays(days - 1L);
        return Result.ok(healthRecordMapper.listRange(user_id, start, LocalDate.now().plusDays(1)));
    }

    /** 今天起未来 N 天日程（授权开关：schedule） */
    @GetMapping("/data/schedule")
    public Result<?> scheduleData(@RequestHeader("X-Service-Token") String token,
                                  @RequestParam long user_id,
                                  @RequestParam(defaultValue = "2") int days) {
        checkToken(token);
        String denied = aiReadDenied(user_id, "schedule", "日程");
        if (denied != null) {
            return Result.error(403, denied);
        }
        LocalDateTime start = LocalDate.now().atStartOfDay();
        List<Schedule> list = scheduleMapper.listDay(user_id, start, start.plusDays(days));
        return Result.ok(list);
    }

    /** 区间生活总览统计（复用统一统计服务；授权开关：expense/health/schedule 中涉及项，总览按全部已授权维度返回） */
    @GetMapping("/data/stats")
    public Result<?> stats(@RequestHeader("X-Service-Token") String token,
                           @RequestParam long user_id,
                           @RequestParam String start,
                           @RequestParam String end) {
        checkToken(token);
        for (String[] t : new String[][]{{"expense", "消费"}, {"health", "健康"}, {"schedule", "日程"}}) {
            String denied = aiReadDenied(user_id, t[0], t[1]);
            if (denied != null) {
                return Result.error(403, denied);
            }
        }
        return Result.ok(statisticsService.overview(user_id, LocalDate.parse(start), LocalDate.parse(end)));
    }

    /** 创建自定义提醒规则（对话式设提醒） */
    @PostMapping("/data/reminder")
    public Result<Map<String, Object>> createReminder(@RequestHeader("X-Service-Token") String token,
                                                      @RequestBody Map<String, Object> body) {
        checkToken(token);
        long userId = ((Number) body.get("user_id")).longValue();
        ReminderRule rule = new ReminderRule();
        rule.setUserId(userId);
        rule.setType(String.valueOf(body.getOrDefault("type", "custom")));
        Object config = body.get("config");
        try {
            rule.setConfig(config == null ? "{}" : objectMapper.writeValueAsString(config));
        } catch (Exception e) {
            return Result.error(400, "提醒配置格式错误");
        }
        rule.setEnabled(true);
        reminderRuleMapper.insert(rule);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", rule.getId());
        data.put("message", "提醒已创建");
        return Result.ok(data);
    }

    /** 校验服务令牌 */
    private void checkToken(String token) {
        if (!serviceToken.equals(token)) {
            throw new BizException(401, "服务令牌无效");
        }
    }

    /** AI 数据授权检查：返回拒绝说明，null 表示允许（未配置默认允许） */
    private String aiReadDenied(long userId, String type, String typeName) {
        User user = userMapper.findById(userId);
        if (user == null) {
            return "用户不存在";
        }
        String json = user.getPrivacySettings();
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> settings = objectMapper.readValue(json, Map.class);
            Object aiRead = settings.get("ai_read");
            if (aiRead instanceof Map<?, ?> map && Boolean.FALSE.equals(map.get(type))) {
                return "用户未授权读取" + typeName + "数据。请建议用户到【个人设置 → AI 数据授权】开启后再试。";
            }
        } catch (Exception ignored) {
        }
        return null;
    }
}
