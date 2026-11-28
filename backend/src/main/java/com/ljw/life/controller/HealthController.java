package com.ljw.life.controller;

import com.ljw.life.common.Result;
import com.ljw.life.entity.HealthRecord;
import com.ljw.life.service.HealthService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/health")
public class HealthController {

    private final HealthService healthService;

    public HealthController(HealthService healthService) {
        this.healthService = healthService;
    }

    /** 每日打卡（存在则更新） */
    @PostMapping("/checkin")
    public Result<HealthRecord> checkIn(@RequestAttribute("userId") Long userId,
                                        @RequestBody HealthRecord body) {
        return Result.ok(healthService.checkIn(userId, body));
    }

    @GetMapping("/today")
    public Result<Map<String, Object>> today(@RequestAttribute("userId") Long userId) {
        return Result.ok(healthService.todayStatus(userId));
    }

    /** 月度打卡（日历热力）：month=2026-11 */
    @GetMapping("/month")
    public Result<List<HealthRecord>> month(@RequestAttribute("userId") Long userId,
                                            @RequestParam String month) {
        return Result.ok(healthService.listMonth(userId, month));
    }

    /** 最近 N 天记录（默认 7） */
    @GetMapping("/recent")
    public Result<List<HealthRecord>> recent(@RequestAttribute("userId") Long userId,
                                             @RequestParam(defaultValue = "7") int days) {
        return Result.ok(healthService.listRecent(userId, Math.min(Math.max(days, 1), 30)));
    }
}
