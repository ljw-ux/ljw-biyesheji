package com.ljw.life.controller;

import com.ljw.life.common.Result;
import com.ljw.life.service.NotificationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public Result<Map<String, Object>> list(@RequestAttribute("userId") Long userId,
                                            @RequestParam(defaultValue = "1") int page) {
        return Result.ok(notificationService.list(userId, page));
    }

    @GetMapping("/unread")
    public Result<Integer> unread(@RequestAttribute("userId") Long userId) {
        return Result.ok(notificationService.unreadCount(userId));
    }

    /** 标记单条已读 */
    @PostMapping("/{id}/read")
    public Result<Void> markRead(@RequestAttribute("userId") Long userId,
                                 @PathVariable Long id) {
        notificationService.markRead(userId, id);
        return Result.ok();
    }

    /** 全部已读 */
    @PostMapping("/read-all")
    public Result<Void> markAllRead(@RequestAttribute("userId") Long userId) {
        notificationService.markRead(userId, null);
        return Result.ok();
    }
}
