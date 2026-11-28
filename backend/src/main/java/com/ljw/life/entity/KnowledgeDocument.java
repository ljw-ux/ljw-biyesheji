package com.ljw.life.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 学习助手知识库文档
 */
@Data
public class KnowledgeDocument {

    private Long id;
    private Long userId;
    private String filename;
    private Integer chunkCount;
    /** processing 解析中 / ready 可用 / failed 失败 */
    private String status;
    private LocalDateTime createdAt;
}
