package com.ljw.life.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 日程
 */
@Data
public class Schedule {

    private Long id;
    private Long userId;
    private String title;
    private String description;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    /** 提前提醒分钟数 */
    private Integer remindMinutes;
    /** 0待开始 1进行中 2完成 3取消 */
    private Integer status;
    private LocalDateTime createdAt;
}
