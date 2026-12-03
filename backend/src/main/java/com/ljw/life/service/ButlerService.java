package com.ljw.life.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ljw.life.common.BizException;
import com.ljw.life.controller.AiClient;
import com.ljw.life.entity.ChatMessage;
import com.ljw.life.entity.ChatSession;
import com.ljw.life.entity.HealthRecord;
import com.ljw.life.entity.Schedule;
import com.ljw.life.entity.User;
import com.ljw.life.entity.WeeklyReport;
import com.ljw.life.mapper.ChatMessageMapper;
import com.ljw.life.mapper.ChatSessionMapper;
import com.ljw.life.mapper.ExpenseRecordMapper;
import com.ljw.life.mapper.HealthRecordMapper;
import com.ljw.life.mapper.ScheduleMapper;
import com.ljw.life.mapper.TodoMapper;
import com.ljw.life.mapper.UserMapper;
import com.ljw.life.mapper.WeeklyReportMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * 生活管家：对话（Agent 工具集）+ 开场简报 + 管家动态 + 每日巡检 + 健康周报
 */
@Slf4j
@Service
public class ButlerService {

    private static final String TYPE_BUTLER = "butler";
    private static final String DYNAMIC_TITLE = "管家动态";
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");
    /** 开场问候语生成失败时的固定兜底文案 */
    private static final String DEFAULT_GREETING = "你好，我是你的生活管家，有什么可以帮你？";

    private final ChatSessionMapper sessionMapper;
    private final ChatMessageMapper messageMapper;
    private final HealthRecordMapper healthRecordMapper;
    private final WeeklyReportMapper weeklyReportMapper;
    private final ScheduleMapper scheduleMapper;
    private final TodoMapper todoMapper;
    private final ExpenseRecordMapper expenseRecordMapper;
    private final UserMapper userMapper;
    private final AiClient aiClient;
    private final NotificationService notificationService;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper()
            // 缓存读回时浮点数按 BigDecimal 解析，保证命中缓存的响应与首次生成严格一致（如 25.50 不退化为 25.5）
            .configure(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS, true);

    public ButlerService(ChatSessionMapper sessionMapper, ChatMessageMapper messageMapper,
                         HealthRecordMapper healthRecordMapper, WeeklyReportMapper weeklyReportMapper,
                         ScheduleMapper scheduleMapper, TodoMapper todoMapper,
                         ExpenseRecordMapper expenseRecordMapper, UserMapper userMapper,
                         AiClient aiClient, NotificationService notificationService,
                         StringRedisTemplate redisTemplate) {
        this.sessionMapper = sessionMapper;
        this.messageMapper = messageMapper;
        this.healthRecordMapper = healthRecordMapper;
        this.weeklyReportMapper = weeklyReportMapper;
        this.scheduleMapper = scheduleMapper;
        this.todoMapper = todoMapper;
        this.expenseRecordMapper = expenseRecordMapper;
        this.userMapper = userMapper;
        this.aiClient = aiClient;
        this.notificationService = notificationService;
        this.redisTemplate = redisTemplate;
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

    /**
     * 管家流式对话（SSE）：用户消息立即落库，AI 回答经 SseEmitter 逐帧透传，
     * done 帧后按完整回答留存 assistant 消息；AI 失败时撤回刚插入的用户消息。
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
        userMsg.setContent(question);
        messageMapper.insert(userMsg);

        List<ChatMessage> recent = new ArrayList<>(messageMapper.listRecent(sessionId, 6));
        Collections.reverse(recent);
        List<Map<String, String>> history = new ArrayList<>();
        for (ChatMessage m : recent) {
            history.add(Map.of("role", m.getRole(), "content", m.getContent()));
        }

        SseEmitter emitter = new SseEmitter(120_000L);
        CompletableFuture.runAsync(() -> {
            StringBuilder answerBuf = new StringBuilder();
            List<Map<String, Object>> trace = new ArrayList<>();
            try {
                aiClient.streamPost("/api/butler/chat/stream",
                        new AiClient.ButlerChatPayload(userId, questionText, history),
                        (event, data) -> {
                            try {
                                if ("delta".equals(event)) {
                                    Map<?, ?> m = objectMapper.readValue(data, Map.class);
                                    answerBuf.append(String.valueOf(m.get("content")));
                                } else if ("tool".equals(event)) {
                                    trace.add(objectMapper.readValue(data, Map.class));
                                }
                                emitter.send(SseEmitter.event().name(event).data(data));
                            } catch (Exception ignored) {
                                // 客户端断开等发送失败，不影响后续
                            }
                        });
                // 完整回答留存
                ChatMessage aiMsg = new ChatMessage();
                aiMsg.setSessionId(sessionId);
                aiMsg.setRole("assistant");
                aiMsg.setContent(answerBuf.toString());
                aiMsg.setCitations(toJson(trace));
                messageMapper.insert(aiMsg);

                ChatSession session = sessionMapper.findById(sessionId, userId);
                if (session != null && ("新会话".equals(session.getTitle()) || session.getTitle() == null)) {
                    sessionMapper.updateTitle(sessionId, userId,
                            questionText.length() > 20 ? questionText.substring(0, 20) + "…" : questionText);
                }
                emitter.send(SseEmitter.event().name("saved").data("{\"ok\":true}"));
                emitter.complete();
            } catch (Exception e) {
                // AI 失败：仅撤回刚插入的用户消息，不影响历史对话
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

    // ---------- 开场简报 ----------

    /**
     * 开场简报：用户每天首次进入管家页面时生成「AI 问候语 + 当日真实数据卡」。
     * 缓存策略：Redis key 为 butler:briefing:{userId}:{yyyyMMdd}，当天内所有请求直接复用
     * 同一份简报（数据与问候语当天不重复生成，避免每次进入都触发聚合查询与 LLM 调用）；
     * TTL 设到次日 0 点，跨天自然失效后重新生成。
     */
    public Map<String, Object> briefing(Long userId) {
        String today = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String key = "butler:briefing:" + userId + ":" + today;
        // 命中当天缓存：直接返回缓存 JSON，不再聚合、不再调用 AI
        try {
            String cached = redisTemplate.opsForValue().get(key);
            if (cached != null && !cached.isBlank()) {
                return objectMapper.readValue(cached, new TypeReference<Map<String, Object>>() {
                });
            }
        } catch (Exception e) {
            log.warn("简报缓存读取失败，降级为实时聚合：{}", e.getMessage());
        }

        // 聚合当日事实（AI 数据授权 ai_read 关闭的类型不出现在 facts，置 null）
        Map<String, Boolean> aiRead = aiReadAllowed(userId);
        Map<String, Object> data = new LinkedHashMap<>();
        // 传入当前时间供 AI 判断问候时段，避免凭空猜测
        data.put("currentTime", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
        data.put("schedule", aiRead.get("schedule") ? buildScheduleFact(userId) : null);
        data.put("todo", buildTodoFact(userId));
        data.put("expense", aiRead.get("expense") ? buildExpenseFact(userId) : null);
        data.put("health", aiRead.get("health") ? buildHealthFact(userId) : null);

        // AI 问候语：失败时降级为固定文案，不拖垮整体
        String greeting;
        try {
            greeting = aiClient.butlerGreeting(data);
        } catch (Exception e) {
            log.warn("开场问候语生成失败，使用默认文案：{}", e.getMessage());
            greeting = DEFAULT_GREETING;
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("greeting", greeting);
        result.put("data", data);

        // 未命中缓存：聚合 + 问候完成后写入 Redis，TTL 到次日 0 点
        try {
            Duration ttl = Duration.between(LocalDateTime.now(), LocalDate.now().plusDays(1).atStartOfDay());
            if (!ttl.isNegative() && !ttl.isZero()) {
                redisTemplate.opsForValue().set(key, objectMapper.writeValueAsString(result), ttl);
            }
        } catch (Exception e) {
            log.warn("简报缓存写入失败：{}", e.getMessage());
        }
        return result;
    }

    /** 读取用户 AI 数据授权（ai_read：expense/health/schedule 三布尔），未配置默认允许 */
    private Map<String, Boolean> aiReadAllowed(Long userId) {
        Map<String, Boolean> allow = new HashMap<>();
        allow.put("schedule", true);
        allow.put("expense", true);
        allow.put("health", true);
        try {
            User user = userMapper.findById(userId);
            String json = user == null ? null : user.getPrivacySettings();
            if (json != null && !json.isBlank()) {
                Map<String, Object> settings = objectMapper.readValue(json,
                        new TypeReference<Map<String, Object>>() {
                        });
                if (settings.get("ai_read") instanceof Map<?, ?> aiRead) {
                    for (String type : List.of("schedule", "expense", "health")) {
                        if (Boolean.FALSE.equals(aiRead.get(type))) {
                            allow.put(type, false);
                        }
                    }
                }
            }
        } catch (Exception ignored) {
            // 授权配置读取失败按默认允许处理，不影响简报整体
        }
        return allow;
    }

    /** 今日日程事实：条数 + 最近一条（今天尚未开始的下一条，全部已过则取最后一条）的时间与标题 */
    private Map<String, Object> buildScheduleFact(Long userId) {
        try {
            LocalDateTime dayStart = LocalDate.now().atStartOfDay();
            List<Schedule> list = scheduleMapper.listDay(userId, dayStart, dayStart.plusDays(1));
            Map<String, Object> fact = new LinkedHashMap<>();
            fact.put("count", list.size());
            if (!list.isEmpty()) {
                LocalDateTime now = LocalDateTime.now();
                Schedule next = null;
                for (Schedule s : list) {
                    if (s.getStartTime() != null && !s.getStartTime().isBefore(now)) {
                        next = s;
                        break;
                    }
                }
                if (next == null) {
                    next = list.get(list.size() - 1);
                }
                fact.put("nextTime", next.getStartTime() == null ? null : HH_MM.format(next.getStartTime()));
                fact.put("nextTitle", next.getTitle());
            }
            return fact;
        } catch (Exception e) {
            log.warn("简报日程数据聚合失败：{}", e.getMessage());
            return null;
        }
    }

    /** 今日待办事实：未完成数 / 总数（复用统一统计聚合） */
    private Map<String, Object> buildTodoFact(Long userId) {
        try {
            Map<String, Object> stats = todoMapper.countStats(userId);
            long total = stats.get("total") == null ? 0 : ((Number) stats.get("total")).longValue();
            long done = stats.get("done") == null ? 0 : ((Number) stats.get("done")).longValue();
            Map<String, Object> fact = new LinkedHashMap<>();
            fact.put("open", total - done);
            fact.put("total", total);
            return fact;
        } catch (Exception e) {
            log.warn("简报待办数据聚合失败：{}", e.getMessage());
            return null;
        }
    }

    /** 消费事实：今日支出 + 本月支出（复用区间收支聚合，type=2 为支出） */
    private Map<String, Object> buildExpenseFact(Long userId) {
        try {
            LocalDate today = LocalDate.now();
            LocalDate monthStart = today.withDayOfMonth(1);
            Map<String, Object> fact = new LinkedHashMap<>();
            fact.put("today", sumExpense(expenseRecordMapper.sumByType(userId, today, today.plusDays(1))));
            fact.put("month", sumExpense(expenseRecordMapper.sumByType(userId, monthStart, today.plusDays(1))));
            return fact;
        } catch (Exception e) {
            log.warn("简报消费数据聚合失败：{}", e.getMessage());
            return null;
        }
    }

    private BigDecimal sumExpense(List<Map<String, Object>> rows) {
        BigDecimal sum = BigDecimal.ZERO;
        if (rows == null) {
            return sum;
        }
        for (Map<String, Object> row : rows) {
            if (((Number) row.get("type")).intValue() == 2 && row.get("total") != null) {
                sum = sum.add(new BigDecimal(row.get("total").toString()));
            }
        }
        return sum;
    }

    /** 健康事实：今日是否打卡 + 睡眠时长/心情分/运动分钟 */
    private Map<String, Object> buildHealthFact(Long userId) {
        try {
            HealthRecord r = healthRecordMapper.findByDate(userId, LocalDate.now());
            Map<String, Object> fact = new LinkedHashMap<>();
            fact.put("checked", r != null);
            if (r != null) {
                fact.put("sleepHours", r.getSleepHours());
                fact.put("mood", r.getMoodLevel());
                fact.put("exerciseMinutes", r.getExerciseMinutes());
            }
            return fact;
        } catch (Exception e) {
            log.warn("简报健康数据聚合失败：{}", e.getMessage());
            return null;
        }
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
