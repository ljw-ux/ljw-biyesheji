package com.ljw.life.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 站内通知
 */
@Data
public class Notification {

    private Long id;
    private Long userId;
    private String type;
    private String title;
    private String content;
    /** system=规则触发 butler=管家生成 */
    private String source;
    private Boolean isRead;
    private LocalDateTime createdAt;
}
