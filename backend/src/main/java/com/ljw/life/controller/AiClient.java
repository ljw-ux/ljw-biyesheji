package com.ljw.life.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ljw.life.common.BizException;
import com.ljw.life.dto.ChatResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

/**
 * AI 服务调用客户端
 */
@Slf4j
@Component
public class AiClient {

    private final RestClient restClient;
    private final String serviceToken;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /** 发往 AI 服务的 RAG 问答请求体（history 为最近若干轮 [{role, content}]） */
    public record RagChatPayload(long user_id, String question, List<Map<String, String>> history) {
    }

    public record RagDeletePayload(long user_id, long doc_id) {
    }

    public record ButlerChatPayload(long user_id, String question, List<Map<String, String>> history) {
    }

    public record ButlerPatrolPayload(long user_id) {
    }

    public record ButlerWeeklyPayload(long user_id, String facts) {
    }

    public record ButlerGreetingPayload(Map<String, Object> facts) {
    }

    public AiClient(@Value("${life.ai.base-url}") String baseUrl,
                    @Value("${life.service-token}") String serviceToken) {
        // 本地服务间通信强制 HTTP/1.1：JDK HttpClient 默认尝试 h2c 升级，
        // uvicorn(h11) 不支持该升级会丢弃请求体导致 422
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        // AI 生成（Agent 多轮/文档解析）可能较慢，读超时放宽到 120s，防止服务挂起拖死请求线程
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(120000);
        this.restClient = RestClient.builder()
                .requestFactory(factory)
                .baseUrl(baseUrl)
                .build();
        this.serviceToken = serviceToken;
    }

    public ChatResponse ragChat(Long userId, String question, List<Map<String, String>> history) {
        try {
            String json = objectMapper.writeValueAsString(new RagChatPayload(userId, question, history));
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

    /** 知识库文档上传：转发给 ai-service 解析 → 切分 → 向量化 → 入 Chroma，返回 chunks 数 */
    @SuppressWarnings("unchecked")
    public int uploadDoc(Long userId, Long docId, String filename, byte[] bytes) {
        try {
            MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
            body.add("file", new ByteArrayResource(bytes) {
                @Override
                public String getFilename() {
                    return filename;
                }
            });
            body.add("user_id", userId);
            body.add("doc_id", docId);
            Map<String, Object> resp = restClient.post()
                    .uri("/api/rag/upload")
                    .header("X-Service-Token", serviceToken)
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(body)
                    .retrieve()
                    .body(Map.class);
            if (resp == null) {
                throw new BizException("AI 服务无响应");
            }
            Object chunks = resp.get("chunks");
            return chunks == null ? 0 : ((Number) chunks).intValue();
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException(500, "AI 服务调用失败：" + e.getMessage());
        }
    }

    /** 删除知识库文档向量（Chroma 同步清理） */
    public void deleteDoc(Long userId, Long docId) {
        try {
            String json = objectMapper.writeValueAsString(new RagDeletePayload(userId, docId));
            restClient.post()
                    .uri("/api/rag/delete")
                    .header("X-Service-Token", serviceToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(json)
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception e) {
            throw new BizException(500, "向量清理失败：" + e.getMessage());
        }
    }

    /** 生活管家对话（Agent 工具调用），返回 {answer, tool_trace} */
    @SuppressWarnings("unchecked")
    public Map<String, Object> butlerChat(Long userId, String question, List<Map<String, String>> history) {
        try {
            String json = objectMapper.writeValueAsString(new ButlerChatPayload(userId, question, history));
            Map<String, Object> resp = restClient.post()
                    .uri("/api/butler/chat")
                    .header("X-Service-Token", serviceToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(json)
                    .retrieve()
                    .body(Map.class);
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

    /** 每日主动巡检，返回 {answer, tool_trace} */
    @SuppressWarnings("unchecked")
    public Map<String, Object> butlerPatrol(Long userId) {
        try {
            String json = objectMapper.writeValueAsString(new ButlerPatrolPayload(userId));
            Map<String, Object> resp = restClient.post()
                    .uri("/api/butler/patrol")
                    .header("X-Service-Token", serviceToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(json)
                    .retrieve()
                    .body(Map.class);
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

    /** 健康周报生成，返回周报文本 */
    @SuppressWarnings("unchecked")
    public String butlerWeekly(Long userId, String facts) {
        try {
            String json = objectMapper.writeValueAsString(new ButlerWeeklyPayload(userId, facts));
            Map<String, Object> resp = restClient.post()
                    .uri("/api/butler/weekly")
                    .header("X-Service-Token", serviceToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(json)
                    .retrieve()
                    .body(Map.class);
            if (resp == null || resp.get("report") == null) {
                throw new BizException("AI 服务无响应");
            }
            return String.valueOf(resp.get("report"));
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException(500, "AI 服务调用失败：" + e.getMessage());
        }
    }

    /** 开场简报问候语：把当日事实数据交给 AI 生成 2-3 句中文开场白 */
    @SuppressWarnings("unchecked")
    public String butlerGreeting(Map<String, Object> facts) {
        try {
            String json = objectMapper.writeValueAsString(new ButlerGreetingPayload(facts));
            Map<String, Object> resp = restClient.post()
                    .uri("/api/butler/greeting")
                    .header("X-Service-Token", serviceToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(json)
                    .retrieve()
                    .body(Map.class);
            if (resp == null || resp.get("greeting") == null) {
                throw new BizException("AI 服务无响应");
            }
            return String.valueOf(resp.get("greeting"));
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException(500, "AI 服务调用失败：" + e.getMessage());
        }
    }
}
