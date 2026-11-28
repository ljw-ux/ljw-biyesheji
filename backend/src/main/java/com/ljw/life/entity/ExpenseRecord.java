package com.ljw.life.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 收支记录
 */
@Data
public class ExpenseRecord {

    private Long id;
    private Long userId;
    /** 1收入 2支出 */
    private Integer type;
    private BigDecimal amount;
    private Long categoryId;
    private String note;
    private LocalDate recordDate;
    private LocalDateTime createdAt;
}
