package com.ljw.life.controller;

import com.ljw.life.common.Result;
import com.ljw.life.dto.ChatRequest;
import com.ljw.life.dto.ChatResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * AI 助手中心接口（登录用户）
 */
@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final AiClient aiClient;

    public AiController(AiClient aiClient) {
        this.aiClient = aiClient;
    }

    /** 学习助手问答（骨架版：转发 AI 服务 RAG 链路） */
    @PostMapping("/chat")
    public Result<ChatResponse> chat(@RequestAttribute("userId") Long userId,
                                     @Valid @RequestBody ChatRequest req) {
        return Result.ok(aiClient.ragChat(userId, req.getQuestion()));
    }
}
