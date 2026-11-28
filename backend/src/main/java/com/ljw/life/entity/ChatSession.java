package com.ljw.life.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * AI 会话（study 学习助手 / butler 生活管家）
 */
@Data
public class ChatSession {

    private Long id;
    private Long userId;
    private String type;
    private String title;
    private LocalDateTime createdAt;
}
