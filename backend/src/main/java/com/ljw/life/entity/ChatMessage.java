package com.ljw.life.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * AI 消息
 */
@Data
public class ChatMessage {

    private Long id;
    private Long sessionId;
    /** user / assistant */
    private String role;
    private String content;
    /** 引用来源 JSON（assistant 消息） */
    private String citations;
    private LocalDateTime createdAt;
}
