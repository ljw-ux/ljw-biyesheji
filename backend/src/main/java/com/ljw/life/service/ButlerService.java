package com.ljw.life.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ljw.life.common.BizException;
import com.ljw.life.controller.AiClient;
import com.ljw.life.entity.ChatMessage;
import com.ljw.life.entity.ChatSession;
import com.ljw.life.entity.HealthRecord;
import com.ljw.life.entity.WeeklyReport;
import com.ljw.life.mapper.ChatMessageMapper;
import com.ljw.life.mapper.ChatSessionMapper;
import com.ljw.life.mapper.HealthRecordMapper;
import com.ljw.life.mapper.WeeklyReportMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 生活管家：对话（Agent 工具集）+ 管家动态 + 每日巡检 + 健康周报
 */
@Slf4j
@Service
public class ButlerService {

    private static final String TYPE_BUTLER = "butler";
    private static final String DYNAMIC_TITLE = "管家动态";

    private final ChatSessionMapper sessionMapper;
    private final ChatMessageMapper messageMapper;
    private final HealthRecordMapper healthRecordMapper;
    private final WeeklyReportMapper weeklyReportMapper;
    private final AiClient aiClient;
    private final NotificationService notificationService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public ButlerService(ChatSessionMapper sessionMapper, ChatMessageMapper messageMapper,
                         HealthRecordMapper healthRecordMapper, WeeklyReportMapper weeklyReportMapper,
                         AiClient aiClient, NotificationService notificationService) {
        this.sessionMapper = sessionMapper;
        this.messageMapper = messageMapper;
        this.healthRecordMapper = healthRecordMapper;
        this.weeklyReportMapper = weeklyReportMapper;
        this.aiClient = aiClient;
        this.notificationService = notificationService;
    }

    // ---------- 对话 ----------
    public ChatSession createSession(Long userId) {
        ChatSession s = new ChatSession();
        s.setUserId(userId);
        s.setType(TYPE_BUTLER);
        s.setTitle("新会话");
        sessionMapper.insert(s);
        return sessionMapper.findById(s.getId(), userId);
    }

    public List<ChatSession> listSessions(Long userId) {
        return sessionMapper.listByUser(userId, TYPE_BUTLER);
    }

    public void deleteSession(Long userId, Long sessionId) {
        requireSession(userId, sessionId);
        messageMapper.deleteBySession(sessionId);
        sessionMapper.delete(sessionId, userId);
    }

    public List<Map<String, Object>> listMessages(Long userId, Long sessionId) {
        requireSession(userId, sessionId);
        List<Map<String, Object>> result = new ArrayList<>();
        for (ChatMessage m : messageMapper.listBySession(sessionId)) {
            result.add(toMessageMap(m));
        }
        return result;
    }

    /** 管家对话：持久化 + Agent 工具调用 */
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

        List<ChatMessage> recent = new ArrayList<>(messageMapper.listRecent(sessionId, 6));
        Collections.reverse(recent);
        List<Map<String, String>> history = new ArrayList<>();
        for (ChatMessage m : recent) {
            history.add(Map.of("role", m.getRole(), "content", m.getContent()));
        }

        Map<String, Object> resp;
        try {
            resp = aiClient.butlerChat(userId, question, history);
        } catch (BizException e) {
            messageMapper.deleteBySession(sessionId);
            throw e;
        }
        String answer = String.valueOf(resp.getOrDefault("answer", ""));
        Object trace = resp.get("tool_trace");

        ChatMessage aiMsg = new ChatMessage();
        aiMsg.setSessionId(sessionId);
        aiMsg.setRole("assistant");
        aiMsg.setContent(answer);
        aiMsg.setCitations(toJson(trace));
        messageMapper.insert(aiMsg);

        ChatSession session = sessionMapper.findById(sessionId, userId);
        if (session != null && ("新会话".equals(session.getTitle()) || session.getTitle() == null)) {
            sessionMapper.updateTitle(sessionId, userId,
                    question.length() > 20 ? question.substring(0, 20) + "…" : question);
        }

        Map<String, Object> data = new HashMap<>();
        data.put("sessionId", sessionId);
        data.put("answer", answer);
        data.put("toolTrace", trace);
        return data;
    }

    // ---------- 管家动态 ----------
    /** 管家动态消息（巡检/周报推送历史） */
    public List<Map<String, Object>> dynamics(Long userId) {
        ChatSession dynamic = ensureDynamicSession(userId);
        List<Map<String, Object>> result = new ArrayList<>();
        for (ChatMessage m : messageMapper.listBySession(dynamic.getId())) {
            result.add(toMessageMap(m));
        }
        return result;
    }

    /** 每日主动巡检：Agent 自主读数据生成提示 → 存动态 → 通知推送 */
    public String patrol(Long userId) {
        Map<String, Object> resp = aiClient.butlerPatrol(userId);
        String answer = String.valueOf(resp.getOrDefault("answer", ""));
        saveDynamic(userId, answer, resp.get("tool_trace"));
        notificationService.push(userId, "butler_patrol", "管家今日提示", answer, "butler");
        return answer;
    }

    /** 每周健康周报：汇总本周数据 → 生成 → 落库 → 通知推送 */
    public String weeklyReport(Long userId) {
        LocalDate today = LocalDate.now();
        LocalDate monday = today.with(DayOfWeek.MONDAY);
        List<HealthRecord> records = healthRecordMapper.listRange(userId, monday, today.plusDays(1));

        int totalExercise = 0;
        BigDecimal sleepSum = BigDecimal.ZERO;
        long moodSum = 0;
        StringBuilder detail = new StringBuilder();
        for (HealthRecord r : records) {
            if (r.getExerciseMinutes() != null) {
                totalExercise += r.getExerciseMinutes();
            }
            if (r.getSleepHours() != null) {
                sleepSum = sleepSum.add(r.getSleepHours());
            }
            if (r.getMoodLevel() != null) {
                moodSum += r.getMoodLevel();
            }
            detail.append(r.getRecordDate()).append("(运动")
                    .append(r.getExerciseMinutes() == null ? "未" : r.getExerciseMinutes()).append("分/睡眠")
                    .append(r.getSleepHours() == null ? "?" : r.getSleepHours()).append("h/心情")
                    .append(r.getMoodLevel() == null ? "?" : r.getMoodLevel()).append(") ");
        }
        StringBuilder facts = new StringBuilder();
        facts.append("本周（").append(monday).append(" 至 ").append(today).append("）健康打卡事实：");
        if (records.isEmpty()) {
            facts.append("本周暂无打卡记录，请鼓励用户开始记录。");
        } else {
            facts.append("打卡 ").append(records.size()).append(" 天；");
            facts.append("运动合计 ").append(totalExercise).append(" 分钟；");
            facts.append("平均睡眠 ")
                    .append(sleepSum.divide(new BigDecimal(records.size()), 1, RoundingMode.HALF_UP)).append(" 小时；");
            facts.append("平均心情评分 ")
                    .append(new BigDecimal(moodSum).divide(new BigDecimal(records.size()), 1, RoundingMode.HALF_UP))
                    .append("（满分5）。明细：").append(detail);
        }

        String report = aiClient.butlerWeekly(userId, facts.toString());
        WeeklyReport wr = new WeeklyReport();
        wr.setUserId(userId);
        wr.setWeekStart(monday);
        wr.setContent(report);
        weeklyReportMapper.upsert(wr);
        saveDynamic(userId, "【本周健康周报】\n" + report, null);
        notificationService.push(userId, "weekly_report", "本周健康周报已生成", report, "butler");
        return report;
    }

    /** 周报历史 */
    public List<WeeklyReport> listReports(Long userId) {
        return weeklyReportMapper.listRecent(userId, 8);
    }

    // ---------- 内部 ----------
    private ChatSession ensureDynamicSession(Long userId) {
        for (ChatSession s : sessionMapper.listByUser(userId, TYPE_BUTLER)) {
            if (DYNAMIC_TITLE.equals(s.getTitle())) {
                return s;
            }
        }
        ChatSession s = new ChatSession();
        s.setUserId(userId);
        s.setType(TYPE_BUTLER);
        s.setTitle(DYNAMIC_TITLE);
        sessionMapper.insert(s);
        return sessionMapper.findById(s.getId(), userId);
    }

    private void saveDynamic(Long userId, String content, Object trace) {
        ChatSession dynamic = ensureDynamicSession(userId);
        ChatMessage m = new ChatMessage();
        m.setSessionId(dynamic.getId());
        m.setRole("assistant");
        m.setContent(content);
        m.setCitations(toJson(trace));
        messageMapper.insert(m);
    }

    private void requireSession(Long userId, Long sessionId) {
        ChatSession s = sessionMapper.findById(sessionId, userId);
        if (s == null || !TYPE_BUTLER.equals(s.getType())) {
            throw new BizException("会话不存在");
        }
    }

    private String toJson(Object obj) {
        if (obj == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return null;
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
                        new TypeReference<List<Map<String, Object>>>() {
                        }));
            } catch (Exception e) {
                map.put("citations", List.of());
            }
        }
        return map;
    }
}
