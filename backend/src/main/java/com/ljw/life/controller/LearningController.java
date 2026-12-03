package com.ljw.life.controller;

import com.ljw.life.common.Result;
import com.ljw.life.entity.ChatSession;
import com.ljw.life.entity.KnowledgeDocument;
import com.ljw.life.service.LearningService;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ai")
public class LearningController {

    private final LearningService learningService;

    public LearningController(LearningService learningService) {
        this.learningService = learningService;
    }

    /** 问答请求体 */
    public record ChatRequest(Long sessionId, String question) {
    }

    // ---------- 会话 ----------
    @PostMapping("/sessions")
    public Result<ChatSession> createSession(@RequestAttribute("userId") Long userId) {
        return Result.ok(learningService.createSession(userId));
    }

    @GetMapping("/sessions")
    public Result<List<ChatSession>> listSessions(@RequestAttribute("userId") Long userId) {
        return Result.ok(learningService.listSessions(userId));
    }

    @DeleteMapping("/sessions/{id}")
    public Result<Void> deleteSession(@RequestAttribute("userId") Long userId, @PathVariable Long id) {
        learningService.deleteSession(userId, id);
        return Result.ok(null);
    }

    @GetMapping("/sessions/{id}/messages")
    public Result<List<Map<String, Object>>> listMessages(@RequestAttribute("userId") Long userId,
                                                          @PathVariable Long id) {
        return Result.ok(learningService.listMessages(userId, id));
    }

    // ---------- 问答 ----------
    @PostMapping("/chat")
    public Result<Map<String, Object>> chat(@RequestAttribute("userId") Long userId,
                                            @RequestBody ChatRequest body) {
        if (body == null || body.sessionId() == null) {
            return Result.error("会话不存在");
        }
        return Result.ok(learningService.chat(userId, body.sessionId(), body.question()));
    }

    /** 学习助手流式问答（SSE）：sources/delta/saved/error 帧逐个推送 */
    @PostMapping(value = "/chat/stream", produces = org.springframework.http.MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chatStream(@RequestAttribute("userId") Long userId,
                                 @RequestBody ChatRequest body) {
        if (body == null || body.sessionId() == null) {
            throw new com.ljw.life.common.BizException("会话不存在");
        }
        return learningService.chatStream(userId, body.sessionId(), body.question());
    }

    // ---------- 知识库 ----------
    @GetMapping("/knowledge")
    public Result<List<KnowledgeDocument>> listDocuments(@RequestAttribute("userId") Long userId) {
        return Result.ok(learningService.listDocuments(userId));
    }

    @PostMapping("/knowledge/upload")
    public Result<KnowledgeDocument> uploadDocument(@RequestAttribute("userId") Long userId,
                                                    @RequestParam("file") MultipartFile file) {
        return Result.ok(learningService.uploadDocument(userId, file));
    }

    @DeleteMapping("/knowledge/{id}")
    public Result<Void> deleteDocument(@RequestAttribute("userId") Long userId, @PathVariable Long id) {
        learningService.deleteDocument(userId, id);
        return Result.ok(null);
    }
}
