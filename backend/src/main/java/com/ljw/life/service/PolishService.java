package com.ljw.life.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.Map;

/**
 * AI 提醒文案润色客户端：调用 ai-service /api/polish
 * 失败返回 null，由调用方降级为规则模板文案（提醒必达优先于文案好看）
 */
@Service
public class PolishService {

    private final RestClient restClient;

    public PolishService(@Value("${life.ai.base-url}") String aiBaseUrl,
                         @Value("${life.service-token}") String serviceToken) {
        this.restClient = RestClient.builder()
                .baseUrl(aiBaseUrl)
                .defaultHeader("X-Service-Token", serviceToken)
                .requestFactory(new org.springframework.http.client.SimpleClientHttpRequestFactory())
                .build();
    }

    /** 润色失败返回 null */
    @SuppressWarnings("unchecked")
    public String polish(String fact) {
        try {
            Map<String, Object> resp = restClient.post()
                    .uri("/api/polish")
                    .body(Map.of("fact", fact))
                    .retrieve()
                    .body(Map.class);
            if (resp != null && resp.get("text") instanceof String text && !text.isBlank()) {
                return text;
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }
}
