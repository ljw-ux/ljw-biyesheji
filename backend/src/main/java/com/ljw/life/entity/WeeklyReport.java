package com.ljw.life.entity;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * AI 健康周报
 */
@Data
public class WeeklyReport {

    private Long id;
    private Long userId;
    /** 本周一日期 */
    private LocalDate weekStart;
    private String content;
    private LocalDateTime createdAt;
}
