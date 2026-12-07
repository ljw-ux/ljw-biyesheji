package com.ljw.life.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 健康打卡（每日一条）
 * exercises/diet 为 JSON 字符串（由服务层校验结构），前端提交对象 → 序列化入库
 */
@Data
public class HealthRecord {

    private Long id;
    private Long userId;
    private LocalDate recordDate;
    /** 运动分钟数（0=未运动；有明细时 = 明细合计，规则任务/统计兼容锚点） */
    private Integer exerciseMinutes;
    private BigDecimal sleepHours;
    /** 心情 1-5（5 最好） */
    private Integer moodLevel;
    private String dietNote;
    /** 运动明细 JSON 数组：[{"name":"跑步","minutes":30}] */
    private String exercises;
    /** 饮食 JSON 对象：{"breakfast":[],"lunch":[],"dinner":[],"snack":[]} */
    private String diet;
    /** 心情标签（开心/平静/疲惫/焦虑/低落等） */
    private String moodTag;
    /** 心情备注 */
    private String moodNote;
    /** 就寝时间（可选，与起床时间都填则自动算 sleepHours） */
    private LocalTime bedTime;
    /** 起床时间（可选） */
    private LocalTime wakeTime;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
