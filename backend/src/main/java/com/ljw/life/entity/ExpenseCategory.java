package com.ljw.life.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 收支分类
 */
@Data
public class ExpenseCategory {

    private Long id;
    private Long userId;
    private String name;
    private Integer sort;
    private LocalDateTime createdAt;
}
