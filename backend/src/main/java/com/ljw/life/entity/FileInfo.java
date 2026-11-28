package com.ljw.life.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文件元信息（磁盘存储）
 */
@Data
public class FileInfo {

    private Long id;
    private Long userId;
    private String filename;
    private String path;
    private String contentType;
    private Long size;
    /** avatar/diary/kb */
    private String bizType;
    private LocalDateTime createdAt;
}
