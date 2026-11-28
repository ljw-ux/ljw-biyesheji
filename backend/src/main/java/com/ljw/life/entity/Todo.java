package com.ljw.life.entity;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 待办
 */
@Data
public class Todo {

    private Long id;
    private Long userId;
    private String title;
    /** 0低 1中 2高 */
    private Integer priority;
    private LocalDate dueDate;
    /** 0未完成 1完成 */
    private Integer status;
    private Integer sortOrder;
    private LocalDateTime createdAt;
}
