package com.ljw.life.controller;

import com.ljw.life.common.Result;
import com.ljw.life.entity.Budget;
import com.ljw.life.entity.ExpenseCategory;
import com.ljw.life.entity.ExpenseRecord;
import com.ljw.life.service.ExpenseService;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/expense")
public class ExpenseController {

    private final ExpenseService expenseService;

    public ExpenseController(ExpenseService expenseService) {
        this.expenseService = expenseService;
    }

    public record CategoryRequest(@NotBlank String name) {
    }

    public record RecordRequest(@NotNull Integer type, @NotNull BigDecimal amount,
                                Long categoryId, String note, LocalDate recordDate) {
    }

    public record BudgetRequest(BigDecimal total, Map<String, BigDecimal> categories) {
    }

    // ---------- 分类 ----------
    @PostMapping("/categories")
    public Result<ExpenseCategory> createCategory(@RequestAttribute("userId") Long userId,
                                                  @RequestBody CategoryRequest req) {
        return Result.ok(expenseService.createCategory(userId, req.name().trim()));
    }

    @DeleteMapping("/categories/{id}")
    public Result<Void> deleteCategory(@RequestAttribute("userId") Long userId, @PathVariable Long id) {
        expenseService.deleteCategory(userId, id);
        return Result.ok();
    }

    @PutMapping("/categories/{id}")
    public Result<Void> updateCategory(@RequestAttribute("userId") Long userId,
                                       @PathVariable Long id,
                                       @RequestBody CategoryRequest req) {
        expenseService.updateCategory(userId, id, req.name().trim());
        return Result.ok();
    }

    @GetMapping("/categories")
    public Result<List<ExpenseCategory>> categories(@RequestAttribute("userId") Long userId) {
        return Result.ok(expenseService.listCategories(userId));
    }

    // ---------- 记录 ----------
    @PostMapping("/records")
    public Result<ExpenseRecord> createRecord(@RequestAttribute("userId") Long userId,
                                              @RequestBody RecordRequest req) {
        ExpenseRecord r = new ExpenseRecord();
        r.setType(req.type());
        r.setAmount(req.amount());
        r.setCategoryId(req.categoryId());
        r.setNote(req.note());
        r.setRecordDate(req.recordDate());
        return Result.ok(expenseService.createRecord(userId, r));
    }

    @DeleteMapping("/records/{id}")
    public Result<Void> deleteRecord(@RequestAttribute("userId") Long userId, @PathVariable Long id) {
        expenseService.deleteRecord(userId, id);
        return Result.ok();
    }

    @GetMapping("/records")
    public Result<Map<String, Object>> records(@RequestAttribute("userId") Long userId,
                                               @RequestParam(required = false) String month,
                                               @RequestParam(required = false) Integer type,
                                               @RequestParam(required = false) Long categoryId,
                                               @RequestParam(required = false) String keyword,
                                               @RequestParam(required = false) BigDecimal minAmount,
                                               @RequestParam(required = false) BigDecimal maxAmount,
                                               @RequestParam(defaultValue = "1") int page) {
        return Result.ok(expenseService.listRecords(userId, month, type, categoryId, keyword, minAmount, maxAmount, page));
    }

    // ---------- 预算 ----------
    @PutMapping("/budget")
    public Result<Void> saveBudget(@RequestAttribute("userId") Long userId,
                                   @RequestBody BudgetRequest req) {
        String month = YearMonth.now().format(DateTimeFormatter.ofPattern("yyyy-MM"));
        Map<Long, BigDecimal> categoryBudgets = new HashMap<>();
        if (req.categories() != null) {
            req.categories().forEach((k, v) -> {
                try {
                    categoryBudgets.put(Long.parseLong(k), v);
                } catch (NumberFormatException ignored) {
                }
            });
        }
        expenseService.saveBudget(userId, month, req.total(), categoryBudgets);
        return Result.ok();
    }

    @GetMapping("/budget")
    public Result<Budget> budget(@RequestAttribute("userId") Long userId,
                                 @RequestParam(required = false) String month) {
        if (month == null) {
            month = YearMonth.now().format(DateTimeFormatter.ofPattern("yyyy-MM"));
        }
        return Result.ok(expenseService.getBudget(userId, month));
    }

    // ---------- 月度汇总 ----------
    @GetMapping("/summary")
    public Result<Map<String, Object>> summary(@RequestAttribute("userId") Long userId,
                                               @RequestParam(required = false) String month) {
        if (month == null) {
            month = YearMonth.now().format(DateTimeFormatter.ofPattern("yyyy-MM"));
        }
        return Result.ok(expenseService.monthlySummary(userId, month));
    }

    // ---------- 管家超支建议（统计报表卡片，无超支返回 null） ----------
    @GetMapping("/butler-advice")
    public Result<Map<String, Object>> butlerAdvice(@RequestAttribute("userId") Long userId) {
        String month = YearMonth.now().format(DateTimeFormatter.ofPattern("yyyy-MM"));
        return Result.ok(expenseService.butlerAdvice(userId, month));
    }
}
