package com.ljw.life.task;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ljw.life.mapper.ExpenseRecordMapper;
import com.ljw.life.service.ExpenseService;
import com.ljw.life.service.NotificationService;
import com.ljw.life.service.PolishService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * 预算超支提醒任务：每日 21:30 集中推送（与健康提醒合并时段）。
 * 规则判定确定性执行；事实数据交给管家润色个性化文案，润色失败降级为模板文案。
 * 当月同类型只提醒一次（Redis 月级去重）。
 */
@Slf4j
@Component
public class BudgetOverTask {

    private static final DateTimeFormatter MONTH_FMT = DateTimeFormatter.ofPattern("yyyy-MM");

    private final ExpenseRecordMapper recordMapper;
    private final ExpenseService expenseService;
    private final NotificationService notificationService;
    private final PolishService polishService;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public BudgetOverTask(ExpenseRecordMapper recordMapper, ExpenseService expenseService,
                          NotificationService notificationService, PolishService polishService,
                          StringRedisTemplate redisTemplate) {
        this.recordMapper = recordMapper;
        this.expenseService = expenseService;
        this.notificationService = notificationService;
        this.polishService = polishService;
        this.redisTemplate = redisTemplate;
    }

    @Scheduled(cron = "0 30 21 * * ?")
    public void checkBudgetOver() {
        String month = YearMonth.now().format(MONTH_FMT);
        List<Map<String, Object>> budgets = recordMapper.listBudgets(month);
        for (Map<String, Object> b : budgets) {
            Long userId = ((Number) b.get("userId")).longValue();
            try {
                checkUser(userId, month, b);
            } catch (Exception e) {
                log.warn("budget check failed userId={}: {}", userId, e.getMessage());
            }
        }
        if (!budgets.isEmpty()) {
            log.info("budget check scanned {} users", budgets.size());
        }
    }

    private void checkUser(Long userId, String month, Map<String, Object> budgetRow) {
        Map<String, Object> summary = expenseService.monthlySummary(userId, month);
        BigDecimal expense = (BigDecimal) summary.get("expense");
        BigDecimal totalBudget = (BigDecimal) summary.get("totalBudget");

        // 总预算超支
        if (Boolean.TRUE.equals(summary.get("overTotal"))) {
            String key = notifKey(userId, month, "total");
            if (markNotified(key)) {
                String fact = String.format("用户本月份消费支出 %.2f 元，月度预算 %s 元，已超支 %s 元（支出占预算 %.0f%%）",
                        expense.doubleValue(), money(totalBudget), money(expense.subtract(totalBudget)),
                        expense.multiply(new BigDecimal(100)).divide(totalBudget, 0, RoundingMode.HALF_UP));
                String content = polishOrFallback(fact,
                        String.format("本月支出 %.2f 元，已超出预算 %s 元，注意控制消费节奏",
                                expense.doubleValue(), money(totalBudget)));
                notificationService.push(userId, "budget_over", "预算超支提醒", content, "butler");
            }
        }

        // 分类超支
        if (!(budgetRow.get("categoryJson") instanceof String cj) || cj.isBlank()) {
            return;
        }
        Map<String, BigDecimal> categoryBudgets = parseCategoryJson(cj);
        if (categoryBudgets.isEmpty()) {
            return;
        }
        for (Map<String, Object> row : castList(summary.get("categories"))) {
            BigDecimal cb = categoryBudgets.get(String.valueOf(row.get("categoryId")));
            if (cb == null || cb.signum() <= 0) {
                continue;
            }
            BigDecimal spent = (BigDecimal) row.get("spent");
            if (spent.compareTo(cb) > 0) {
                String key = notifKey(userId, month, "cat" + row.get("categoryId"));
                if (markNotified(key)) {
                    String name = String.valueOf(row.get("name"));
                    String fact = String.format("用户本月「%s」类消费支出 %.2f 元，该类预算 %s 元，已超支 %s 元",
                            name, spent.doubleValue(), money(cb), money(spent.subtract(cb)));
                    String content = polishOrFallback(fact,
                            String.format("本月「%s」支出 %.2f 元，已超出该类预算 %s 元",
                                    name, spent.doubleValue(), money(cb)));
                    notificationService.push(userId, "budget_over", "分类预算超支", content, "butler");
                }
            }
        }
    }

    private String polishOrFallback(String fact, String fallback) {
        String polished = polishService.polish(fact);
        return polished == null ? fallback : polished;
    }

    private String notifKey(Long userId, String month, String scope) {
        return "budget:notified:" + userId + ":" + month + ":" + scope;
    }

    /** 当月未提醒过则标记并返回 true */
    private boolean markNotified(String key) {
        Boolean first = redisTemplate.opsForValue().setIfAbsent(key, "1", Duration.ofDays(40));
        return Boolean.TRUE.equals(first);
    }

    private Map<String, BigDecimal> parseCategoryJson(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, BigDecimal>>() {
            });
        } catch (Exception e) {
            return Map.of();
        }
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> castList(Object o) {
        return o instanceof List ? (List<Map<String, Object>>) o : List.of();
    }

    private String money(BigDecimal v) {
        return v == null ? "0" : v.stripTrailingZeros().toPlainString();
    }
}
