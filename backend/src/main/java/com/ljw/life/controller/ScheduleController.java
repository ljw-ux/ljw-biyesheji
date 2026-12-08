package com.ljw.life.controller;

import com.ljw.life.common.Result;
import com.ljw.life.dto.ScheduleRequest;
import com.ljw.life.entity.Schedule;
import com.ljw.life.service.ScheduleService;
import jakarta.validation.Valid;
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

import java.util.List;

@RestController
@RequestMapping("/api/schedule")
public class ScheduleController {

    private final ScheduleService scheduleService;

    public ScheduleController(ScheduleService scheduleService) {
        this.scheduleService = scheduleService;
    }

    @PostMapping
    public Result<Schedule> create(@RequestAttribute("userId") Long userId,
                                   @Valid @RequestBody ScheduleRequest req) {
        Schedule s = new Schedule();
        s.setTitle(req.getTitle());
        s.setDescription(req.getDescription());
        s.setStartTime(req.getStartTime());
        s.setEndTime(req.getEndTime());
        s.setRemindMinutes(req.getRemindMinutes());
        return Result.ok(scheduleService.create(userId, s));
    }

    @PutMapping("/{id}")
    public Result<Schedule> update(@RequestAttribute("userId") Long userId,
                                   @PathVariable Long id,
                                   @Valid @RequestBody ScheduleRequest req) {
        Schedule s = new Schedule();
        s.setTitle(req.getTitle());
        s.setDescription(req.getDescription());
        s.setStartTime(req.getStartTime());
        s.setEndTime(req.getEndTime());
        s.setRemindMinutes(req.getRemindMinutes());
        return Result.ok(scheduleService.update(userId, id, s));
    }

    @PutMapping("/{id}/status")
    public Result<Schedule> updateStatus(@RequestAttribute("userId") Long userId,
                                         @PathVariable Long id,
                                         @RequestBody Schedule body) {
        return Result.ok(scheduleService.updateStatus(userId, id, body.getStatus()));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@RequestAttribute("userId") Long userId, @PathVariable Long id) {
        scheduleService.delete(userId, id);
        return Result.ok();
    }

    /** 月视图：month=2026-12 */
    @GetMapping("/month")
    public Result<List<Schedule>> month(@RequestAttribute("userId") Long userId,
                                        @RequestParam String month) {
        return Result.ok(scheduleService.listMonth(userId, month));
    }

    /** 当日：date=2026-12-05 */
    @GetMapping("/day")
    public Result<List<Schedule>> day(@RequestAttribute("userId") Long userId,
                                      @RequestParam String date) {
        return Result.ok(scheduleService.listDay(userId, date));
    }

    /** 区间：start/end=yyyy-MM-dd，含 start 不含 end（周视图用） */
    @GetMapping("/range")
    public Result<List<Schedule>> range(@RequestAttribute("userId") Long userId,
                                        @RequestParam String start,
                                        @RequestParam String end) {
        return Result.ok(scheduleService.listRange(userId, start, end));
    }
}
