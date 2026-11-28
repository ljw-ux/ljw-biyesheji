package com.ljw.life.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ljw.life.common.BizException;
import com.ljw.life.common.Result;
import com.ljw.life.dto.ChatResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * AI 服务调用客户端
 */
@Slf4j
@Component
public class AiClient {

    private final RestClient restClient;
    private final String serviceToken;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /** 发往 AI 服务的请求体 */
    public record RagChatPayload(long user_id, String question) {
    }

    public AiClient(@Value("${life.ai.base-url}") String baseUrl,
                    @Value("${life.service-token}") String serviceToken) {
        // 本地服务间通信强制 HTTP/1.1：JDK HttpClient 默认尝试 h2c 升级，
        // uvicorn(h11) 不支持该升级会丢弃请求体导致 422
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        this.restClient = RestClient.builder()
                .requestFactory(factory)
                .baseUrl(baseUrl)
                .build();
        this.serviceToken = serviceToken;
    }

    public ChatResponse ragChat(Long userId, String question) {
        try {
            String json = objectMapper.writeValueAsString(new RagChatPayload(userId, question));
            log.debug("AI request payload: {}", json);
            ChatResponse resp = restClient.post()
                    .uri("/api/rag/chat")
                    .header("X-Service-Token", serviceToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(json)
                    .retrieve()
                    .body(ChatResponse.class);
            if (resp == null) {
                throw new BizException("AI 服务无响应");
            }
            return resp;
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException(500, "AI 服务调用失败：" + e.getMessage());
        }
    }
}
