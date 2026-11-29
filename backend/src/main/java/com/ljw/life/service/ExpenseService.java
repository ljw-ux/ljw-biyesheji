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
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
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
    private final ObjectMapper objectMapper = new ObjectMapper();

    public ExpenseService(ExpenseRecordMapper recordMapper, ExpenseCategoryMapper categoryMapper,
                          BudgetMapper budgetMapper) {
        this.recordMapper = recordMapper;
        this.categoryMapper = categoryMapper;
        this.budgetMapper = budgetMapper;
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
        return recordMapper.findById(r.getId(), userId);
    }

    public Map<String, Object> listRecords(Long userId, String month, Integer type, Long categoryId, int page) {
        int offset = Math.max(page - 1, 0) * 15;
        List<ExpenseRecord> list = recordMapper.list(userId, month, type, categoryId, offset);
        int total = recordMapper.count(userId, month, type, categoryId);
        Map<String, Object> data = new HashMap<>();
        data.put("list", list);
        data.put("total", total);
        data.put("hasMore", offset + list.size() < total);
        return data;
    }

    public void deleteRecord(Long userId, Long id) {
        if (recordMapper.findById(id, userId) == null) {
            throw new BizException("记录不存在");
        }
        recordMapper.delete(id, userId);
    }

    // ---------- 预算 ----------
    public void saveBudget(Long userId, String month, BigDecimal total, Map<Long, BigDecimal> categoryBudgets) {
        if (total == null || total.signum() < 0) {
            total = BigDecimal.ZERO;
        }
        Budget b = new Budget();
        b.setUserId(userId);
        b.setMonth(month);
        b.setTotalAmount(total);
        try {
            b.setCategoryJson(objectMapper.writeValueAsString(categoryBudgets == null ? Map.of() : categoryBudgets));
        } catch (Exception e) {
            throw new BizException("分类预算格式错误");
        }
        budgetMapper.upsert(b);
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
}
