package com.ljw.life.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 提醒规则
 */
@Data
public class ReminderRule {

    private Long id;
    private Long userId;
    /** budget/health/custom */
    private String type;
    /** 阈值/时间/文案配置 JSON */
    private String config;
    private Boolean enabled;
    private LocalDateTime createdAt;
}
