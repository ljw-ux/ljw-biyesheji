package com.ljw.life.controller;

import com.ljw.life.common.Result;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import com.ljw.life.entity.ChatSession;
import com.ljw.life.entity.WeeklyReport;
import com.ljw.life.service.ButlerService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/butler")
public class ButlerController {

    private final ButlerService butlerService;

    public ButlerController(ButlerService butlerService) {
        this.butlerService = butlerService;
    }

    public record ChatRequest(Long sessionId, String question) {
    }

    // ---------- 会话 ----------
    @PostMapping("/sessions")
    public Result<ChatSession> createSession(@RequestAttribute("userId") Long userId) {
        return Result.ok(butlerService.createSession(userId));
    }

    @GetMapping("/sessions")
    public Result<List<ChatSession>> listSessions(@RequestAttribute("userId") Long userId) {
        return Result.ok(butlerService.listSessions(userId));
    }

    @DeleteMapping("/sessions/{id}")
    public Result<Void> deleteSession(@RequestAttribute("userId") Long userId, @PathVariable Long id) {
        butlerService.deleteSession(userId, id);
        return Result.ok(null);
    }

    @GetMapping("/sessions/{id}/messages")
    public Result<List<Map<String, Object>>> listMessages(@RequestAttribute("userId") Long userId,
                                                          @PathVariable Long id) {
        return Result.ok(butlerService.listMessages(userId, id));
    }

    // ---------- 对话 ----------
    @PostMapping("/chat")
    public Result<Map<String, Object>> chat(@RequestAttribute("userId") Long userId,
                                            @RequestBody ChatRequest body) {
        if (body == null || body.sessionId() == null) {
            return Result.error("会话不存在");
        }
        return Result.ok(butlerService.chat(userId, body.sessionId(), body.question()));
    }

    /** 管家流式对话（SSE）：tool/delta/saved/error 帧逐个推送 */
    @PostMapping(value = "/chat/stream", produces = org.springframework.http.MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chatStream(@RequestAttribute("userId") Long userId,
                                 @RequestBody ChatRequest body) {
        if (body == null || body.sessionId() == null) {
            throw new com.ljw.life.common.BizException("会话不存在");
        }
        return butlerService.chatStream(userId, body.sessionId(), body.question());
    }

    // ---------- 开场简报 ----------
    /** 每天首次进入管家页面时调用：AI 问候语 + 当日数据卡（后端按 用户+日期 当天缓存） */
    @GetMapping("/briefing")
    public Result<Map<String, Object>> briefing(@RequestAttribute("userId") Long userId) {
        return Result.ok(butlerService.briefing(userId));
    }

    // ---------- 动态与周报 ----------
    /** 用户手动触发一次每日巡检（不等定时任务） */
    @PostMapping("/patrol")
    public Result<String> patrolNow(@RequestAttribute("userId") Long userId) {
        return Result.ok(butlerService.patrol(userId));
    }

    @GetMapping("/dynamics")
    public Result<List<Map<String, Object>>> dynamics(@RequestAttribute("userId") Long userId) {
        return Result.ok(butlerService.dynamics(userId));
    }

    @GetMapping("/reports")
    public Result<List<WeeklyReport>> reports(@RequestAttribute("userId") Long userId) {
        return Result.ok(butlerService.listReports(userId));
    }
}
