package com.ljw.life.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 月度预算
 */
@Data
public class Budget {

    private Long id;
    private Long userId;
    /** yyyy-MM */
    private String month;
    private BigDecimal totalAmount;
    /** 分类预算 JSON：{分类id: 金额} */
    private String categoryJson;
    private LocalDateTime createdAt;
}
