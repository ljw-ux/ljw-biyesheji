package com.ljw.life.task;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ljw.life.entity.User;
import com.ljw.life.mapper.UserMapper;
import com.ljw.life.service.ButlerService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

/**
 * 管家每日主动巡检：每分钟检查当前时间是否到达用户配置的巡检时间（默认 21:00），
 * 用户可在设置页关闭（butler.daily_enabled）或修改时间（butler.daily_time）。
 * Redis 天级 key 防止重复触发。
 */
@Slf4j
@Component
public class ButlerPatrolTask {

    private final UserMapper userMapper;
    private final ButlerService butlerService;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public ButlerPatrolTask(UserMapper userMapper, ButlerService butlerService, StringRedisTemplate redisTemplate) {
        this.userMapper = userMapper;
        this.butlerService = butlerService;
        this.redisTemplate = redisTemplate;
    }

    @Scheduled(cron = "0 * * * * ?")
    public void patrol() {
        String now = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
        String today = LocalDate.now().toString();
        for (User user : userMapper.listAll()) {
            Map<String, Object> butlerCfg = butlerConfig(user);
            if (!Boolean.TRUE.equals(butlerCfg.get("daily_enabled"))) {
                continue;
            }
            String dailyTime = String.valueOf(butlerCfg.getOrDefault("daily_time", "21:00"));
            if (!dailyTime.equals(now)) {
                continue;
            }
            String key = "butler:patrol:" + user.getId() + ":" + today;
            try {
                Boolean first = redisTemplate.opsForValue().setIfAbsent(key, "1", Duration.ofHours(25));
                if (!Boolean.TRUE.equals(first)) {
                    continue;
                }
            } catch (Exception e) {
                log.warn("Redis 巡检去重不可用: {}", e.getMessage());
            }
            try {
                log.info("管家巡检开始 userId={}", user.getId());
                butlerService.patrol(user.getId());
                log.info("管家巡检完成 userId={}", user.getId());
            } catch (Exception e) {
                log.error("管家巡检失败 userId={}", user.getId(), e);
                try {
                    redisTemplate.delete(key);
                } catch (Exception ex) {
                    log.warn("巡检去重键清理失败 userId={}: {}", user.getId(), ex.getMessage());
                }
            }
        }
    }

    private Map<String, Object> butlerConfig(User user) {
        String json = user.getPrivacySettings();
        if (json == null || json.isBlank()) {
            return Map.of("daily_enabled", true);
        }
        try {
            Map<String, Object> settings = objectMapper.readValue(json,
                    new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {
                    });
            Object butler = settings.get("butler");
            if (butler instanceof Map<?, ?> map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> cfg = (Map<String, Object>) map;
                Object enabled = cfg.get("daily_enabled");
                return Map.of("daily_enabled", enabled == null || Boolean.TRUE.equals(enabled),
                        "daily_time", String.valueOf(cfg.getOrDefault("daily_time", "21:00")));
            }
        } catch (Exception ignored) {
        }
        return Map.of("daily_enabled", true);
    }
}
