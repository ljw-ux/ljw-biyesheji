package com.ljw.life.task;

import com.ljw.life.mapper.UserMapper;
import com.ljw.life.service.ButlerService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 每周健康周报：周日 20:00 汇总本周健康数据 → DeepSeek 生成 → weekly_report 落库 → 通知推送
 */
@Slf4j
@Component
public class WeeklyReportTask {

    private final UserMapper userMapper;
    private final ButlerService butlerService;

    public WeeklyReportTask(UserMapper userMapper, ButlerService butlerService) {
        this.userMapper = userMapper;
        this.butlerService = butlerService;
    }

    @Scheduled(cron = "0 0 20 * * SUN")
    public void weeklyReport() {
        for (var user : userMapper.listAll()) {
            try {
                log.info("健康周报生成开始 userId={}", user.getId());
                butlerService.weeklyReport(user.getId());
                log.info("健康周报生成完成 userId={}", user.getId());
            } catch (Exception e) {
                log.error("健康周报生成失败 userId={}", user.getId(), e);
            }
        }
    }
}
