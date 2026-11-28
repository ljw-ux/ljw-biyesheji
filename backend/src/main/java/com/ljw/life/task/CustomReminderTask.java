package com.ljw.life.task;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ljw.life.entity.ReminderRule;
import com.ljw.life.mapper.ReminderRuleMapper;
import com.ljw.life.service.NotificationService;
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
 * 自定义提醒推送：每分钟扫描管家/设置页创建的 custom 规则，
 * 时间到达（config.time == HH:mm）时推送通知。Redis 天级 key 去重。
 */
@Slf4j
@Component
public class CustomReminderTask {

    private final ReminderRuleMapper reminderRuleMapper;
    private final NotificationService notificationService;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public CustomReminderTask(ReminderRuleMapper reminderRuleMapper, NotificationService notificationService,
                              StringRedisTemplate redisTemplate) {
        this.reminderRuleMapper = reminderRuleMapper;
        this.notificationService = notificationService;
        this.redisTemplate = redisTemplate;
    }

    @Scheduled(cron = "0 * * * * ?")
    public void remind() {
        String now = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
        String today = LocalDate.now().toString();
        for (ReminderRule rule : reminderRuleMapper.listEnabledCustom()) {
            String time = null;
            String text = "到啦，别忘了这件小事";
            try {
                Map<String, Object> config = objectMapper.readValue(rule.getConfig(),
                        new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {
                        });
                time = config.get("time") == null ? null : String.valueOf(config.get("time"));
                if (config.get("text") != null) {
                    text = String.valueOf(config.get("text"));
                }
            } catch (Exception e) {
                log.warn("提醒规则配置解析失败 id={}", rule.getId());
            }
            if (time == null || !time.equals(now)) {
                continue;
            }
            String key = "reminder:custom:" + rule.getId() + ":" + today;
            try {
                Boolean first = redisTemplate.opsForValue().setIfAbsent(key, "1", Duration.ofHours(25));
                if (!Boolean.TRUE.equals(first)) {
                    continue;
                }
            } catch (Exception ignored) {
            }
            try {
                notificationService.push(rule.getUserId(), "custom", "定时提醒", text, "system");
                log.info("自定义提醒已推送 ruleId={} userId={}", rule.getId(), rule.getUserId());
            } catch (Exception e) {
                log.error("自定义提醒推送失败 ruleId={}", rule.getId(), e);
            }
        }
    }
}
