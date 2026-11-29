package com.ljw.life.task;

import com.ljw.life.entity.Schedule;
import com.ljw.life.mapper.ScheduleMapper;
import com.ljw.life.service.NotificationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 日程到点提醒任务：每分钟扫描"开始时间-提前提醒分钟"已到达的待开始日程。
 * Redis setnx 当日去重，避免同一日程重复提醒。
 */
@Slf4j
@Component
public class ScheduleReminderTask {

    private final ScheduleMapper scheduleMapper;
    private final NotificationService notificationService;
    private final StringRedisTemplate redisTemplate;

    public ScheduleReminderTask(ScheduleMapper scheduleMapper,
                                NotificationService notificationService,
                                StringRedisTemplate redisTemplate) {
        this.scheduleMapper = scheduleMapper;
        this.notificationService = notificationService;
        this.redisTemplate = redisTemplate;
    }

    @Scheduled(cron = "0 * * * * ?")
    public void remindDueSchedules() {
        LocalDateTime now = LocalDateTime.now();
        List<Schedule> due = scheduleMapper.scanDueReminders(now);
        for (Schedule s : due) {
            String key = "sched:remind:" + s.getId();
            Boolean first;
            try {
                first = redisTemplate.opsForValue().setIfAbsent(key, "1", Duration.ofHours(25));
            } catch (Exception e) {
                log.error("schedule reminder redis setnx failed id={}", s.getId(), e);
                continue;
            }
            if (!Boolean.TRUE.equals(first)) {
                continue;
            }
            try {
                String time = s.getStartTime().format(DateTimeFormatter.ofPattern("HH:mm"));
                notificationService.push(s.getUserId(), "schedule_due",
                        "日程提醒",
                        "「" + s.getTitle() + "」将于 " + time + " 开始，请提前做好准备",
                        "system");
            } catch (Exception e) {
                // 单条推送失败不中断本轮扫描，并清除去重键以便下一分钟重试
                log.error("schedule reminder push failed id={}", s.getId(), e);
                try {
                    redisTemplate.delete(key);
                } catch (Exception ex) {
                    log.error("schedule reminder dedup key cleanup failed id={}", s.getId(), ex);
                }
            }
        }
        if (!due.isEmpty()) {
            log.info("schedule reminder scanned {} due", due.size());
        }
    }
}
