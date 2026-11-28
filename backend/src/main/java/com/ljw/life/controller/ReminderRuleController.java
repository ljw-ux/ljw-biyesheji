package com.ljw.life.controller;

import com.ljw.life.common.Result;
import com.ljw.life.entity.ReminderRule;
import com.ljw.life.service.ReminderRuleService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/reminder/rules")
public class ReminderRuleController {

    private final ReminderRuleService reminderRuleService;

    public ReminderRuleController(ReminderRuleService reminderRuleService) {
        this.reminderRuleService = reminderRuleService;
    }

    @GetMapping
    public Result<List<ReminderRule>> list(@RequestAttribute("userId") Long userId) {
        return Result.ok(reminderRuleService.list(userId));
    }

    @PostMapping
    public Result<Map<String, Object>> create(@RequestAttribute("userId") Long userId,
                                              @RequestBody Map<String, Object> body) {
        Long id = reminderRuleService.create(userId,
                (String) body.get("type"),
                body.get("config"),
                !Boolean.FALSE.equals(body.get("enabled")));
        return Result.ok(Map.of("id", id));
    }

    @PutMapping("/{id}")
    public Result<Void> update(@RequestAttribute("userId") Long userId,
                               @PathVariable Long id,
                               @RequestBody Map<String, Object> body) {
        reminderRuleService.update(userId, id,
                (String) body.get("type"),
                body.get("config"),
                !Boolean.FALSE.equals(body.get("enabled")));
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@RequestAttribute("userId") Long userId,
                               @PathVariable Long id) {
        reminderRuleService.delete(userId, id);
        return Result.ok();
    }
}
