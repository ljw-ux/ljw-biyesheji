package com.ljw.life.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 健康打卡（每日一条）
 */
@Data
public class HealthRecord {

    private Long id;
    private Long userId;
    private LocalDate recordDate;
    /** 运动分钟数（0=未运动） */
    private Integer exerciseMinutes;
    private BigDecimal sleepHours;
    /** 心情 1-5（5 最好） */
    private Integer moodLevel;
    private String dietNote;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
