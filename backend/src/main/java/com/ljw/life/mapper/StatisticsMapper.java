package com.ljw.life.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 统计可视化聚合查询（start 均为含当天开始，end 均为排他边界）
 */
@Mapper
public interface StatisticsMapper {

    /** 区间月度收支趋势：[{month, type, total}] */
    @Select("SELECT DATE_FORMAT(record_date, '%Y-%m') AS month, type, SUM(amount) AS total " +
            "FROM expense_record WHERE user_id = #{userId} AND record_date >= #{start} " +
            "GROUP BY month, type ORDER BY month")
    List<Map<String, Object>> expenseTrend(Long userId, LocalDate start);

    /** 区间收支汇总：[{type, total}]（按日精确区间，避免边界月整月计入） */
    @Select("SELECT type, SUM(amount) AS total FROM expense_record " +
            "WHERE user_id = #{userId} AND record_date >= #{start} AND record_date < #{end} " +
            "GROUP BY type")
    List<Map<String, Object>> expenseRange(Long userId, LocalDate start, LocalDate end);

    /** 区间消费分类占比（含分类名） */
    @Select("SELECT IFNULL(c.name, '未分类') AS name, SUM(r.amount) AS total " +
            "FROM expense_record r LEFT JOIN expense_category c ON r.category_id = c.id " +
            "WHERE r.user_id = #{userId} AND r.type = 2 AND r.record_date >= #{start} AND r.record_date < #{end} " +
            "GROUP BY name ORDER BY total DESC")
    List<Map<String, Object>> expenseCategory(Long userId, LocalDate start, LocalDate end);

    /** 区间日程时段分布（按开始时间分桶） */
    @Select("SELECT CASE WHEN HOUR(start_time) < 6 THEN '凌晨' " +
            "WHEN HOUR(start_time) < 12 THEN '上午' " +
            "WHEN HOUR(start_time) < 18 THEN '下午' " +
            "ELSE '晚上' END AS slot, COUNT(*) AS cnt " +
            "FROM schedule WHERE user_id = #{userId} AND start_time >= #{start} AND start_time < #{end} " +
            "GROUP BY slot")
    List<Map<String, Object>> scheduleSlots(Long userId, LocalDateTime start, LocalDateTime end);

    /** 区间月度打卡天数：[{month, days}] */
    @Select("SELECT DATE_FORMAT(record_date, '%Y-%m') AS month, COUNT(*) AS days " +
            "FROM health_record WHERE user_id = #{userId} AND record_date >= #{start} " +
            "GROUP BY month ORDER BY month")
    List<Map<String, Object>> checkinDays(Long userId, LocalDate start);

    /** 区间日记篇数 */
    @Select("SELECT COUNT(*) FROM diary WHERE user_id = #{userId} AND created_at >= #{start} AND created_at < #{end}")
    long countDiary(Long userId, LocalDateTime start, LocalDateTime end);

    /** 区间日程数 */
    @Select("SELECT COUNT(*) FROM schedule WHERE user_id = #{userId} AND start_time >= #{start} AND start_time < #{end}")
    long countSchedule(Long userId, LocalDateTime start, LocalDateTime end);

    /** 区间打卡天数 */
    @Select("SELECT COUNT(*) FROM health_record WHERE user_id = #{userId} AND record_date >= #{start} AND record_date < #{end}")
    long countCheckin(Long userId, LocalDate start, LocalDate end);

    /** 区间消费明细（Excel 导出用，含分类名） */
    @Select("SELECT r.record_date, r.type, IFNULL(c.name, '未分类') AS category_name, r.amount, r.note " +
            "FROM expense_record r LEFT JOIN expense_category c ON r.category_id = c.id " +
            "WHERE r.user_id = #{userId} AND r.record_date >= #{start} AND r.record_date < #{end} " +
            "ORDER BY r.record_date, r.id")
    List<Map<String, Object>> listExpenseDetail(Long userId, LocalDate start, LocalDate end);
}
