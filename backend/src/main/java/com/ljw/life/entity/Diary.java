package com.ljw.life.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 日记随笔
 */
@Data
public class Diary {

    private Long id;
    private Long userId;
    private String title;
    /** 富文本 HTML */
    private String contentHtml;
    /** 纯文本（关键词检索用） */
    private String contentText;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
