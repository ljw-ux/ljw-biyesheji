package com.ljw.life.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ljw.life.common.BizException;
import com.ljw.life.entity.Budget;
import com.ljw.life.entity.ExpenseCategory;
import com.ljw.life.entity.ExpenseRecord;
import com.ljw.life.mapper.BudgetMapper;
import com.ljw.life.mapper.ExpenseCategoryMapper;
import com.ljw.life.mapper.ExpenseRecordMapper;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 消费记账：分类 / 记录 / 预算 / 月度汇总（该汇总同时是"统一统计服务"的消费维度雏形，D6 扩展）
 */
@Service
public class ExpenseService {

    private final ExpenseRecordMapper recordMapper;
    private final ExpenseCategoryMapper categoryMapper;
    private final BudgetMapper budgetMapper;
    private final PolishService polishService;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public ExpenseService(ExpenseRecordMapper recordMapper, ExpenseCategoryMapper categoryMapper,
                          BudgetMapper budgetMapper, PolishService polishService,
                          StringRedisTemplate redisTemplate) {
        this.recordMapper = recordMapper;
        this.categoryMapper = categoryMapper;
        this.budgetMapper = budgetMapper;
        this.polishService = polishService;
        this.redisTemplate = redisTemplate;
    }

    // ---------- 分类 ----------
    public ExpenseCategory createCategory(Long userId, String name) {
        if (categoryMapper.countByName(userId, name) > 0) {
            throw new BizException("分类已存在");
        }
        ExpenseCategory c = new ExpenseCategory();
        c.setUserId(userId);
        c.setName(name);
        categoryMapper.insert(c);
        return c;
    }

    public void deleteCategory(Long userId, Long id) {
        if (categoryMapper.findById(id, userId) == null) {
            throw new BizException("分类不存在");
        }
        categoryMapper.delete(id, userId);
    }

    public void updateCategory(Long userId, Long id, String name) {
        ExpenseCategory old = categoryMapper.findById(id, userId);
        if (old == null) {
            throw new BizException("分类不存在");
        }
        if (!old.getName().equals(name) && categoryMapper.countByName(userId, name) > 0) {
            throw new BizException("分类已存在");
        }
        old.setName(name);
        categoryMapper.update(old);
    }

    public List<ExpenseCategory> listCategories(Long userId) {
        return categoryMapper.listByUser(userId);
    }

    // ---------- 记录 ----------
    public ExpenseRecord createRecord(Long userId, ExpenseRecord r) {
        r.setUserId(userId);
        if (r.getType() == null || r.getType() < 1 || r.getType() > 2) {
            throw new BizException("类型无效");
        }
        if (r.getAmount() == null || r.getAmount().signum() <= 0) {
            throw new BizException("金额必须大于 0");
        }
        if (r.getRecordDate() == null) {
            r.setRecordDate(LocalDate.now());
        }
        // 校验分类归属，防止把记录挂到他人分类
        if (r.getCategoryId() != null && categoryMapper.findById(r.getCategoryId(), userId) == null) {
            throw new BizException("分类不存在");
        }
        recordMapper.insert(r);
        invalidateAdviceCache(userId, r.getRecordDate());
        return recordMapper.findById(r.getId(), userId);
    }

    public Map<String, Object> listRecords(Long userId, String month, Integer type, Long categoryId,
                                           String keyword, BigDecimal minAmount, BigDecimal maxAmount, int page) {
        int offset = Math.max(page - 1, 0) * 15;
        List<ExpenseRecord> list = recordMapper.list(userId, month, type, categoryId, keyword, minAmount, maxAmount, offset);
        int total = recordMapper.count(userId, month, type, categoryId, keyword, minAmount, maxAmount);
        Map<String, Object> data = new HashMap<>();
        data.put("list", list);
        data.put("total", total);
        data.put("hasMore", offset + list.size() < total);
        return data;
    }

    public void deleteRecord(Long userId, Long id) {
        ExpenseRecord old = recordMapper.findById(id, userId);
        if (old == null) {
            throw new BizException("记录不存在");
        }
        recordMapper.delete(id, userId);
        invalidateAdviceCache(userId, old.getRecordDate());
    }

    /** 记账变动后清除对应月份的管家超支建议缓存 */
    private void invalidateAdviceCache(Long userId, LocalDate recordDate) {
        try {
            redisTemplate.delete("budget:advice:" + userId + ":" + YearMonth.from(recordDate).format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM")));
        } catch (Exception ignored) {
        }
    }

    // ---------- 预算 ----------
    public void saveBudget(Long userId, String month, BigDecimal total, Map<Long, BigDecimal> categoryBudgets) {
        if (total == null || total.signum() < 0) {
            throw new BizException("总预算不能为负数");
        }
        Map<Long, BigDecimal> budgets = categoryBudgets == null ? Map.of() : categoryBudgets;
        if (budgets.values().stream().anyMatch(v -> v == null || v.signum() < 0)) {
            throw new BizException("分类预算不能为负数");
        }
        // 分类预算总和不得超过总预算（与前端校验一致的兜底）
        BigDecimal sum = budgets.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (total.signum() > 0 && sum.compareTo(total) > 0) {
            throw new BizException("各分类预算总和（" + sum.stripTrailingZeros().toPlainString() + "）不能超过总预算（" + total.stripTrailingZeros().toPlainString() + "）");
        }
        Budget b = new Budget();
        b.setUserId(userId);
        b.setMonth(month);
        b.setTotalAmount(total);
        try {
            b.setCategoryJson(objectMapper.writeValueAsString(budgets));
        } catch (Exception e) {
            throw new BizException("分类预算格式错误");
        }
        budgetMapper.upsert(b);
        invalidateAdviceCache(userId, YearMonth.parse(month).atDay(1));
    }

    public Budget getBudget(Long userId, String month) {
        return budgetMapper.find(userId, month);
    }

    // ---------- 月度汇总（概览卡 + 超支判定共用） ----------
    public Map<String, Object> monthlySummary(Long userId, String month) {
        YearMonth ym = YearMonth.parse(month);
        LocalDate start = ym.atDay(1);
        LocalDate end = ym.plusMonths(1).atDay(1);

        BigDecimal income = BigDecimal.ZERO;
        BigDecimal expense = BigDecimal.ZERO;
        for (Map<String, Object> row : recordMapper.sumByType(userId, start, end)) {
            BigDecimal total = row.get("total") == null ? BigDecimal.ZERO : new BigDecimal(row.get("total").toString());
            if (((Number) row.get("type")).intValue() == 1) {
                income = total;
            } else {
                expense = total;
            }
        }

        // 分类支出
        Map<String, BigDecimal> categoryExpense = new HashMap<>();
        for (Map<String, Object> row : recordMapper.sumExpenseByCategory(userId, start, end)) {
            categoryExpense.put(String.valueOf(row.get("categoryId")),
                    row.get("total") == null ? BigDecimal.ZERO : new BigDecimal(row.get("total").toString()));
        }

        // 预算与分类明细
        Budget budget = budgetMapper.find(userId, month);
        BigDecimal totalBudget = budget == null ? BigDecimal.ZERO : budget.getTotalAmount();
        Map<String, BigDecimal> categoryBudgets = new HashMap<>();
        if (budget != null && budget.getCategoryJson() != null && !budget.getCategoryJson().isBlank()) {
            try {
                categoryBudgets = objectMapper.readValue(budget.getCategoryJson(),
                        new TypeReference<Map<String, BigDecimal>>() {
                        });
            } catch (Exception ignored) {
            }
        }

        List<Map<String, Object>> categoryRows = new ArrayList<>();
        for (ExpenseCategory c : categoryMapper.listByUser(userId)) {
            BigDecimal spent = categoryExpense.getOrDefault(String.valueOf(c.getId()), BigDecimal.ZERO);
            BigDecimal cb = categoryBudgets.get(String.valueOf(c.getId()));
            if (spent.signum() == 0 && cb == null) {
                continue;
            }
            categoryRows.add(Map.of(
                    "categoryId", c.getId(),
                    "name", c.getName(),
                    "spent", spent,
                    "budget", cb == null ? BigDecimal.ZERO : cb));
        }

        Map<String, Object> data = new HashMap<>();
        data.put("month", month);
        data.put("income", income);
        data.put("expense", expense);
        data.put("totalBudget", totalBudget);
        data.put("remaining", totalBudget.subtract(expense));
        data.put("overTotal", totalBudget.signum() > 0 && expense.compareTo(totalBudget) > 0);
        data.put("categories", categoryRows);
        return data;
    }

    // ---------- 管家超支建议（统计报表卡片展示） ----------
    /**
     * 超支时返回超支概况 + 生活管家控制建议（AI 生成，失败降级模板）；
     * 无超支返回 null。结果缓存 12 小时，避免每次进页面都调用 AI。
     */
    public Map<String, Object> butlerAdvice(Long userId, String month) {
        String cacheKey = "budget:advice:" + userId + ":" + month;
        try {
            String cached = redisTemplate.opsForValue().get(cacheKey);
            if (cached != null) {
                return "none".equals(cached) ? null
                        : objectMapper.readValue(cached, new TypeReference<Map<String, Object>>() {
                        });
            }
        } catch (Exception ignored) {
        }

        Map<String, Object> summary = monthlySummary(userId, month);
        BigDecimal expense = (BigDecimal) summary.get("expense");
        BigDecimal totalBudget = (BigDecimal) summary.get("totalBudget");
        boolean overTotal = Boolean.TRUE.equals(summary.get("overTotal"));

        // 收集超支分类明细
        List<Map<String, Object>> overspent = new ArrayList<>();
        StringBuilder catFact = new StringBuilder();
        for (Object o : (List<?>) summary.getOrDefault("categories", List.of())) {
            if (!(o instanceof Map<?, ?> row)) {
                continue;
            }
            BigDecimal cb = (BigDecimal) row.get("budget");
            BigDecimal spent = (BigDecimal) row.get("spent");
            if (cb == null || cb.signum() <= 0 || spent == null || spent.compareTo(cb) <= 0) {
                continue;
            }
            String name = String.valueOf(row.get("name"));
            BigDecimal over = spent.subtract(cb);
            overspent.add(Map.of("name", name, "spent", money(spent), "budget", money(cb), "over", money(over)));
            if (catFact.length() > 0) {
                catFact.append("、");
            }
            catFact.append(name).append("超").append(money(over)).append("元");
        }

        if (!overTotal && overspent.isEmpty()) {
            trySetCache(cacheKey, "none");
            return null;
        }

        BigDecimal overAmount = overTotal ? expense.subtract(totalBudget) : BigDecimal.ZERO;
        int percent = totalBudget.signum() > 0
                ? expense.multiply(new BigDecimal(100)).divide(totalBudget, 0, RoundingMode.HALF_UP).intValue()
                : 0;

        // 组装事实交给管家润色，失败降级模板文案
        String fact = String.format("用户本月消费支出 %s 元，月度预算 %s 元，已超支 %s 元（支出占预算 %d%%）",
                money(expense), money(totalBudget), money(overAmount), percent);
        if (catFact.length() > 0) {
            fact += "，其中" + catFact;
        }
        fact += "。请以生活管家的口吻，给出一条简短的超支控制建议";
        String advice = polishService.polish(fact);
        if (advice == null || advice.isBlank()) {
            advice = String.format("本月已超支 %s 元%s，建议控制非必要开销，优先保障刚需支出，为下月留出缓冲",
                    money(overAmount), catFact.length() > 0 ? "（" + catFact + "）" : "");
        }

        Map<String, Object> data = new HashMap<>();
        data.put("month", month);
        data.put("expense", money(expense));
        data.put("totalBudget", money(totalBudget));
        data.put("overAmount", money(overAmount));
        data.put("percent", percent);
        data.put("overspent", overspent);
        data.put("advice", advice);
        try {
            trySetCache(cacheKey, objectMapper.writeValueAsString(data));
        } catch (Exception ignored) {
        }
        return data;
    }

    private String money(BigDecimal v) {
        return v == null ? "0" : v.stripTrailingZeros().toPlainString();
    }

    private void trySetCache(String key, String value) {
        try {
            redisTemplate.opsForValue().set(key, value, Duration.ofHours(12));
        } catch (Exception ignored) {
        }
    }
}
