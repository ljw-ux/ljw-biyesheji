package com.ljw.life.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ljw.life.common.BizException;
import com.ljw.life.controller.AiClient;
import com.ljw.life.dto.ChatResponse;
import com.ljw.life.entity.ChatMessage;
import com.ljw.life.entity.ChatSession;
import com.ljw.life.entity.KnowledgeDocument;
import com.ljw.life.mapper.ChatMessageMapper;
import com.ljw.life.mapper.ChatSessionMapper;
import com.ljw.life.mapper.KnowledgeDocumentMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * 学习助手：多会话管理 + 上下文记忆 + 知识库文档管理
 */
@Slf4j
@Service
public class LearningService {

    private static final String TYPE_STUDY = "study";
    private static final String DEFAULT_TITLE = "新会话";
    private static final int HISTORY_LIMIT = 6;
    private static final Set<String> ALLOWED_EXT = Set.of("txt", "md", "pdf", "docx");

    private final ChatSessionMapper sessionMapper;
    private final ChatMessageMapper messageMapper;
    private final KnowledgeDocumentMapper docMapper;
    private final AiClient aiClient;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public LearningService(ChatSessionMapper sessionMapper, ChatMessageMapper messageMapper,
                           KnowledgeDocumentMapper docMapper, AiClient aiClient) {
        this.sessionMapper = sessionMapper;
        this.messageMapper = messageMapper;
        this.docMapper = docMapper;
        this.aiClient = aiClient;
    }

    // ---------- 会话 ----------
    public ChatSession createSession(Long userId) {
        ChatSession s = new ChatSession();
        s.setUserId(userId);
        s.setType(TYPE_STUDY);
        s.setTitle(DEFAULT_TITLE);
        sessionMapper.insert(s);
        return sessionMapper.findById(s.getId(), userId);
    }

    public List<ChatSession> listSessions(Long userId) {
        return sessionMapper.listByUser(userId, TYPE_STUDY);
    }

    public void deleteSession(Long userId, Long sessionId) {
        requireSession(userId, sessionId);
        messageMapper.deleteBySession(sessionId);
        sessionMapper.delete(sessionId, userId);
    }

    /** 会话消息列表（citations JSON 解析为列表） */
    public List<Map<String, Object>> listMessages(Long userId, Long sessionId) {
        requireSession(userId, sessionId);
        List<Map<String, Object>> result = new ArrayList<>();
        for (ChatMessage m : messageMapper.listBySession(sessionId)) {
            result.add(toMessageMap(m));
        }
        return result;
    }

    // ---------- 问答 ----------
    public Map<String, Object> chat(Long userId, Long sessionId, String question) {
        requireSession(userId, sessionId);
        if (question == null || question.isBlank()) {
            throw new BizException("问题不能为空");
        }
        question = question.trim();
        if (question.length() > 500) {
            question = question.substring(0, 500);
        }

        ChatMessage userMsg = new ChatMessage();
        userMsg.setSessionId(sessionId);
        userMsg.setRole("user");
        userMsg.setContent(question);
        messageMapper.insert(userMsg);

        // 上下文记忆：最近 N 条历史按时间正序传入
        List<ChatMessage> recent = new ArrayList<>(messageMapper.listRecent(sessionId, HISTORY_LIMIT));
        Collections.reverse(recent);
        List<Map<String, String>> history = new ArrayList<>();
        for (ChatMessage m : recent) {
            history.add(Map.of("role", m.getRole(), "content", m.getContent()));
        }

        ChatResponse resp;
        try {
            resp = aiClient.ragChat(userId, question, history);
        } catch (BizException e) {
            // 失败时仅撤回刚插入的用户消息，不影响历史对话
            messageMapper.deleteById(userMsg.getId(), sessionId);
            throw e;
        }

        ChatMessage aiMsg = new ChatMessage();
        aiMsg.setSessionId(sessionId);
        aiMsg.setRole("assistant");
        aiMsg.setContent(resp.getAnswer());
        try {
            aiMsg.setCitations(objectMapper.writeValueAsString(resp.getSources()));
        } catch (Exception e) {
            aiMsg.setCitations("[]");
        }
        messageMapper.insert(aiMsg);

        ChatSession session = sessionMapper.findById(sessionId, userId);
        if (session != null && (DEFAULT_TITLE.equals(session.getTitle()) || session.getTitle() == null)) {
            sessionMapper.updateTitle(sessionId, userId,
                    question.length() > 20 ? question.substring(0, 20) + "…" : question);
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("sessionId", sessionId);
        data.put("answer", resp.getAnswer());
        data.put("sources", resp.getSources());
        return data;
    }

    /**
     * 学习助手流式问答（SSE）：先透传 sources 帧，再透传 delta 帧，
     * done 帧后留存 assistant 消息（citations=引用来源）；AI 失败撤回用户消息。
     */
    public SseEmitter chatStream(Long userId, Long sessionId, String question) {
        requireSession(userId, sessionId);
        if (question == null || question.isBlank()) {
            throw new BizException("问题不能为空");
        }
        String q = question.trim();
        if (q.length() > 500) {
            q = q.substring(0, 500);
        }
        final String questionText = q;

        ChatMessage userMsg = new ChatMessage();
        userMsg.setSessionId(sessionId);
        userMsg.setRole("user");
        userMsg.setContent(questionText);
        messageMapper.insert(userMsg);

        List<ChatMessage> recent = new ArrayList<>(messageMapper.listRecent(sessionId, HISTORY_LIMIT));
        Collections.reverse(recent);
        List<Map<String, String>> history = new ArrayList<>();
        for (ChatMessage m : recent) {
            history.add(Map.of("role", m.getRole(), "content", m.getContent()));
        }

        SseEmitter emitter = new SseEmitter(120_000L);
        CompletableFuture.runAsync(() -> {
            StringBuilder answerBuf = new StringBuilder();
            List<Map<String, Object>> sources = new ArrayList<>();
            try {
                aiClient.streamPost("/api/rag/chat/stream",
                        new AiClient.RagChatPayload(userId, questionText, history),
                        (event, data) -> {
                            try {
                                if ("delta".equals(event)) {
                                    Map<?, ?> m = objectMapper.readValue(data, Map.class);
                                    answerBuf.append(String.valueOf(m.get("content")));
                                } else if ("sources".equals(event)) {
                                    Map<?, ?> m = objectMapper.readValue(data, Map.class);
                                    Object list = m.get("sources");
                                    if (list instanceof List<?> l) {
                                        for (Object o : l) {
                                            if (o instanceof Map<?, ?> sm) {
                                                sources.add(new LinkedHashMap<>((Map<String, Object>) sm));
                                            }
                                        }
                                    }
                                }
                                emitter.send(SseEmitter.event().name(event).data(data));
                            } catch (Exception ignored) {
                                // 发送失败不影响后续帧
                            }
                        });
                ChatMessage aiMsg = new ChatMessage();
                aiMsg.setSessionId(sessionId);
                aiMsg.setRole("assistant");
                aiMsg.setContent(answerBuf.toString());
                aiMsg.setCitations(objectMapper.writeValueAsString(sources));
                messageMapper.insert(aiMsg);

                ChatSession session = sessionMapper.findById(sessionId, userId);
                if (session != null && (DEFAULT_TITLE.equals(session.getTitle()) || session.getTitle() == null)) {
                    sessionMapper.updateTitle(sessionId, userId,
                            questionText.length() > 20 ? questionText.substring(0, 20) + "…" : questionText);
                }
                emitter.send(SseEmitter.event().name("saved").data("{\"ok\":true}"));
                emitter.complete();
            } catch (Exception e) {
                messageMapper.deleteById(userMsg.getId(), sessionId);
                try {
                    emitter.send(SseEmitter.event().name("error")
                            .data("{\"message\":\"AI 服务暂时不可用，请稍后再试\"}"));
                    emitter.complete();
                } catch (Exception ignored) {
                    // 会话已断开
                }
            }
        });
        return emitter;
    }

    // ---------- 知识库 ----------
    public KnowledgeDocument uploadDocument(Long userId, MultipartFile mf) {
        String original = mf.getOriginalFilename() == null ? "" : mf.getOriginalFilename();
        int dot = original.lastIndexOf('.');
        String ext = dot < 0 ? "" : original.substring(dot + 1).toLowerCase();
        if (!ALLOWED_EXT.contains(ext)) {
            throw new BizException("仅支持 txt/md/pdf/docx 格式");
        }
        KnowledgeDocument doc = new KnowledgeDocument();
        doc.setUserId(userId);
        doc.setFilename(original);
        doc.setChunkCount(0);
        doc.setStatus("processing");
        docMapper.insert(doc);

        try {
            int chunks = aiClient.uploadDoc(userId, doc.getId(), original, mf.getBytes());
            if (chunks == 0) {
                docMapper.updateStatus(doc.getId(), userId, "failed", 0);
                throw new BizException("未能解析出文本内容");
            }
            docMapper.updateStatus(doc.getId(), userId, "ready", chunks);
        } catch (BizException e) {
            docMapper.updateStatus(doc.getId(), userId, "failed", 0);
            throw e;
        } catch (Exception e) {
            log.error("知识库解析异常 docId={}", doc.getId(), e);
            docMapper.updateStatus(doc.getId(), userId, "failed", 0);
            throw new BizException("知识库解析失败，请稍后重试");
        }
        return docMapper.findById(doc.getId(), userId);
    }

    public List<KnowledgeDocument> listDocuments(Long userId) {
        return docMapper.listByUser(userId);
    }

    public void deleteDocument(Long userId, Long docId) {
        if (docMapper.findById(docId, userId) == null) {
            throw new BizException("文档不存在");
        }
        aiClient.deleteDoc(userId, docId);
        docMapper.delete(docId, userId);
    }

    // ---------- 内部 ----------
    private void requireSession(Long userId, Long sessionId) {
        if (sessionMapper.findById(sessionId, userId) == null) {
            throw new BizException("会话不存在");
        }
    }

    private Map<String, Object> toMessageMap(ChatMessage m) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", m.getId());
        map.put("role", m.getRole());
        map.put("content", m.getContent());
        map.put("createdAt", m.getCreatedAt());
        if (m.getCitations() != null && !m.getCitations().isBlank()) {
            try {
                map.put("citations", objectMapper.readValue(m.getCitations(),
                        new com.fasterxml.jackson.core.type.TypeReference<List<Map<String, Object>>>() {
                        }));
            } catch (Exception e) {
                map.put("citations", List.of());
            }
        }
        return map;
    }
}
