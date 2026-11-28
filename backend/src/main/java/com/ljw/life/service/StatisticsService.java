package com.ljw.life.service;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.ExcelWriter;
import com.alibaba.excel.write.metadata.WriteSheet;
import com.ljw.life.common.BizException;
import com.ljw.life.entity.HealthRecord;
import com.ljw.life.mapper.HealthRecordMapper;
import com.ljw.life.mapper.StatisticsMapper;
import com.ljw.life.mapper.TodoMapper;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 统一统计服务：统计报表页展示与生活管家（D8）复用同一份聚合逻辑
 */
@Service
public class StatisticsService {

    private static final DateTimeFormatter MONTH_FMT = DateTimeFormatter.ofPattern("yyyy-MM");
    private static final List<String> SLOTS = List.of("凌晨", "上午", "下午", "晚上");

    private final StatisticsMapper statisticsMapper;
    private final HealthRecordMapper healthRecordMapper;
    private final TodoMapper todoMapper;

    public StatisticsService(StatisticsMapper statisticsMapper, HealthRecordMapper healthRecordMapper,
                             TodoMapper todoMapper) {
        this.statisticsMapper = statisticsMapper;
        this.healthRecordMapper = healthRecordMapper;
        this.todoMapper = todoMapper;
    }

    /** 近 N 个完整月（含本月）的起始月，返回最早一个月的 1 号 */
    public static LocalDate monthsAgoStart(int months) {
        return YearMonth.now().minusMonths(months - 1L).atDay(1);
    }

    /** 总览 + 全部图表数据（一次拉齐） */
    public Map<String, Object> summary(Long userId, LocalDate start, LocalDate end) {
        if (end.isBefore(start)) {
            throw new BizException("结束日期不能早于开始日期");
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("overview", overview(userId, start, end));
        data.put("expenseTrend", expenseTrend(userId, 6));
        data.put("category", expenseCategory(userId, start, end));
        data.put("scheduleDist", scheduleDist(userId, start, end));
        data.put("checkinRate", checkinRate(userId, 6));
        return data;
    }

    /** 区间总览指标 */
    public Map<String, Object> overview(Long userId, LocalDate start, LocalDate end) {
        LocalDateTime dtStart = start.atStartOfDay();
        LocalDateTime dtEnd = end.plusDays(1).atStartOfDay();

        BigDecimal income = BigDecimal.ZERO;
        BigDecimal expense = BigDecimal.ZERO;
        for (Map<String, Object> row : statisticsMapper.expenseTrend(userId, start)) {
            String month = String.valueOf(row.get("month"));
            if (month.compareTo(MONTH_FMT.format(start)) < 0 || month.compareTo(MONTH_FMT.format(end)) > 0) {
                continue;
            }
            BigDecimal total = row.get("total") == null ? BigDecimal.ZERO : new BigDecimal(row.get("total").toString());
            if (((Number) row.get("type")).intValue() == 1) {
                income = income.add(total);
            } else {
                expense = expense.add(total);
            }
        }

        Map<String, Object> todoStats = todoMapper.countStats(userId);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("income", income);
        data.put("expense", expense);
        data.put("checkinDays", statisticsMapper.countCheckin(userId, start, end.plusDays(1)));
        data.put("diaryCount", statisticsMapper.countDiary(userId, dtStart, dtEnd));
        data.put("scheduleCount", statisticsMapper.countSchedule(userId, dtStart, dtEnd));
        data.put("todoTotal", todoStats.get("total") == null ? 0L : ((Number) todoStats.get("total")).longValue());
        data.put("todoDone", todoStats.get("done") == null ? 0L : ((Number) todoStats.get("done")).longValue());
        return data;
    }

    /** 近 N 月月度收支趋势（缺失月补 0） */
    public List<Map<String, Object>> expenseTrend(Long userId, int months) {
        LocalDate start = monthsAgoStart(months);
        Map<String, Map<String, Object>> byMonth = new LinkedHashMap<>();
        YearMonth ym = YearMonth.from(start);
        for (int i = 0; i < months; i++) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("month", MONTH_FMT.format(ym.atDay(1)));
            row.put("income", BigDecimal.ZERO);
            row.put("expense", BigDecimal.ZERO);
            byMonth.put(String.valueOf(row.get("month")), row);
            ym = ym.plusMonths(1);
        }
        for (Map<String, Object> row : statisticsMapper.expenseTrend(userId, start)) {
            Map<String, Object> target = byMonth.get(String.valueOf(row.get("month")));
            if (target == null) {
                continue;
            }
            BigDecimal total = row.get("total") == null ? BigDecimal.ZERO : new BigDecimal(row.get("total").toString());
            target.put(((Number) row.get("type")).intValue() == 1 ? "income" : "expense", total);
        }
        return new ArrayList<>(byMonth.values());
    }

    /** 区间消费分类占比 */
    public List<Map<String, Object>> expenseCategory(Long userId, LocalDate start, LocalDate end) {
        List<Map<String, Object>> rows = statisticsMapper.expenseCategory(userId, start, end.plusDays(1));
        for (Map<String, Object> row : rows) {
            row.put("total", row.get("total") == null ? BigDecimal.ZERO : new BigDecimal(row.get("total").toString()));
        }
        return rows;
    }

    /** 区间日程时段分布（四桶补 0） */
    public List<Map<String, Object>> scheduleDist(Long userId, LocalDate start, LocalDate end) {
        Map<String, Map<String, Object>> bySlot = new LinkedHashMap<>();
        for (String slot : SLOTS) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("slot", slot);
            row.put("count", 0L);
            bySlot.put(slot, row);
        }
        for (Map<String, Object> row : statisticsMapper.scheduleSlots(userId, start.atStartOfDay(),
                end.plusDays(1).atStartOfDay())) {
            Map<String, Object> target = bySlot.get(String.valueOf(row.get("slot")));
            if (target != null) {
                target.put("count", ((Number) row.get("cnt")).longValue());
            }
        }
        return new ArrayList<>(bySlot.values());
    }

    /** 近 N 月打卡完成率（缺失月补 0） */
    public List<Map<String, Object>> checkinRate(Long userId, int months) {
        LocalDate start = monthsAgoStart(months);
        Map<String, Map<String, Object>> byMonth = new LinkedHashMap<>();
        YearMonth ym = YearMonth.from(start);
        for (int i = 0; i < months; i++) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("month", MONTH_FMT.format(ym.atDay(1)));
            row.put("days", 0L);
            row.put("totalDays", ym.lengthOfMonth());
            byMonth.put(String.valueOf(row.get("month")), row);
            ym = ym.plusMonths(1);
        }
        for (Map<String, Object> row : statisticsMapper.checkinDays(userId, start)) {
            Map<String, Object> target = byMonth.get(String.valueOf(row.get("month")));
            if (target != null) {
                target.put("days", ((Number) row.get("days")).longValue());
            }
        }
        for (Map<String, Object> row : byMonth.values()) {
            long days = ((Number) row.get("days")).longValue();
            long totalDays = ((Number) row.get("totalDays")).longValue();
            row.put("rate", totalDays == 0 ? 0.0 : Math.round(days * 1000.0 / totalDays) / 10.0);
        }
        return new ArrayList<>(byMonth.values());
    }

    /** Excel 导出（汇总 + 消费明细 + 健康打卡明细 + 月度趋势），.xlsx */
    public byte[] exportExcel(Long userId, LocalDate start, LocalDate end) throws IOException {
        Map<String, Object> overview = overview(userId, start, end);
        List<Map<String, Object>> categories = expenseCategory(userId, start, end);
        List<Map<String, Object>> rates = checkinRate(userId, 6);
        List<Map<String, Object>> trends = expenseTrend(userId, 6);
        List<Map<String, Object>> expenseDetail = statisticsMapper.listExpenseDetail(userId, start, end.plusDays(1));
        List<HealthRecord> healthDetail = healthRecordMapper.listRange(userId, start, end.plusDays(1));

        // Sheet1 统计汇总（指标区块 + 分类支出 + 打卡完成率）
        List<List<Object>> summaryRows = new ArrayList<>();
        summaryRows.add(List.of("统计区间", start + " ~ " + end));
        summaryRows.add(List.of("区间收入(元)", money((BigDecimal) overview.get("income"))));
        summaryRows.add(List.of("区间支出(元)", money((BigDecimal) overview.get("expense"))));
        summaryRows.add(List.of("打卡天数(天)", overview.get("checkinDays")));
        summaryRows.add(List.of("日记篇数(篇)", overview.get("diaryCount")));
        summaryRows.add(List.of("日程数(个)", overview.get("scheduleCount")));
        summaryRows.add(List.of("待办完成率", overview.get("todoDone") + "/" + overview.get("todoTotal")));
        summaryRows.add(new ArrayList<>());
        summaryRows.add(List.of("分类支出", "金额(元)"));
        for (Map<String, Object> c : categories) {
            summaryRows.add(List.of(c.get("name"), money((BigDecimal) c.get("total"))));
        }
        summaryRows.add(new ArrayList<>());
        summaryRows.add(List.of("月份", "打卡天数", "当月天数", "完成率(%)"));
        for (Map<String, Object> r : rates) {
            summaryRows.add(List.of(r.get("month"), r.get("days"), r.get("totalDays"), r.get("rate")));
        }

        // Sheet2 消费明细
        List<List<String>> expenseHead = List.of(List.of("日期"), List.of("类型"), List.of("分类"),
                List.of("金额(元)"), List.of("备注"));
        List<List<Object>> expenseRows = new ArrayList<>();
        for (Map<String, Object> r : expenseDetail) {
            expenseRows.add(List.of(
                    String.valueOf(r.get("record_date")),
                    ((Number) r.get("type")).intValue() == 1 ? "收入" : "支出",
                    String.valueOf(r.get("category_name")),
                    r.get("amount") == null ? "" : new BigDecimal(r.get("amount").toString()).stripTrailingZeros().toPlainString(),
                    r.get("note") == null ? "" : String.valueOf(r.get("note"))));
        }

        // Sheet3 健康打卡明细
        List<List<String>> healthHead = List.of(List.of("日期"), List.of("运动(分钟)"), List.of("睡眠(小时)"),
                List.of("心情(1-5)"), List.of("饮食备注"));
        List<List<Object>> healthRows = new ArrayList<>();
        for (HealthRecord h : healthDetail) {
            healthRows.add(List.of(
                    String.valueOf(h.getRecordDate()),
                    h.getExerciseMinutes() == null ? "未运动" : String.valueOf(h.getExerciseMinutes()),
                    h.getSleepHours() == null ? "" : h.getSleepHours().stripTrailingZeros().toPlainString(),
                    h.getMoodLevel() == null ? "" : String.valueOf(h.getMoodLevel()),
                    h.getDietNote() == null ? "" : h.getDietNote()));
        }

        // Sheet4 月度收支趋势
        List<List<String>> trendHead = List.of(List.of("月份"), List.of("收入(元)"), List.of("支出(元)"));
        List<List<Object>> trendRows = new ArrayList<>();
        for (Map<String, Object> t : trends) {
            trendRows.add(List.of(t.get("month"), money((BigDecimal) t.get("income")),
                    money((BigDecimal) t.get("expense"))));
        }

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (ExcelWriter writer = EasyExcel.write(bos).build()) {
            WriteSheet s1 = EasyExcel.writerSheet(0, "统计汇总").build();
            writer.write(summaryRows, s1);
            WriteSheet s2 = EasyExcel.writerSheet(1, "消费明细").head(expenseHead).build();
            writer.write(expenseRows, s2);
            WriteSheet s3 = EasyExcel.writerSheet(2, "健康打卡明细").head(healthHead).build();
            writer.write(healthRows, s3);
            WriteSheet s4 = EasyExcel.writerSheet(3, "月度收支趋势").head(trendHead).build();
            writer.write(trendRows, s4);
        }
        return bos.toByteArray();
    }

    private static String money(BigDecimal v) {
        return v == null ? "0" : v.stripTrailingZeros().toPlainString();
    }
}
