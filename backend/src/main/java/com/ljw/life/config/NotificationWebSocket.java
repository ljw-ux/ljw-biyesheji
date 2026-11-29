package com.ljw.life.config;

import com.ljw.life.common.JwtUtil;
import com.ljw.life.common.SpringContextHolder;
import com.ljw.life.dto.NotifyMessage;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.websocket.OnClose;
import jakarta.websocket.OnError;
import jakarta.websocket.OnOpen;
import jakarta.websocket.Session;
import jakarta.websocket.server.PathParam;
import jakarta.websocket.server.ServerEndpoint;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 通知 WebSocket 端点：/ws/notification?token=JWT
 * 握手不走 MVC 拦截器，故在 onOpen 中用 token 参数校验身份
 */
@Slf4j
@Component
@ServerEndpoint(value = "/ws/notification")
public class NotificationWebSocket {

    /** userId -> 在线会话（同一用户多标签页共用一个，简化处理） */
    private static final Map<Long, Session> SESSIONS = new ConcurrentHashMap<>();
    private static final ObjectMapper MAPPER = new ObjectMapper();

    @OnOpen
    public void onOpen(Session session, @PathParam("token") String token) {
        try {
            String query = session.getRequestParameterMap().get("token") == null
                    ? token : session.getRequestParameterMap().get("token").get(0);
            Long userId = SpringContextHolder.getBean(JwtUtil.class).parseUserId(query);
            session.getUserProperties().put("userId", userId);
            SESSIONS.put(userId, session);
            log.info("ws connected, userId={}", userId);
        } catch (Exception e) {
            log.warn("ws auth failed: {}", e.getMessage());
            try (session) {
                session.close();
            } catch (IOException ignored) {
            }
        }
    }

    @OnClose
    public void onClose(Session session) {
        Object userId = session.getUserProperties().get("userId");
        if (userId != null) {
            // 仅当存储的会话就是当前会话时才移除，避免多标签页时新会话被旧会话的关闭误删
            SESSIONS.remove(userId, session);
        }
    }

    @OnError
    public void onError(Session session, Throwable t) {
        log.debug("ws error: {}", t.getMessage());
    }

    /** 向指定用户推送通知（未在线则忽略，用户上线后从通知中心拉取） */
    public static void send(Long userId, NotifyMessage msg) {
        Session session = SESSIONS.get(userId);
        if (session == null || !session.isOpen()) {
            return;
        }
        try {
            session.getAsyncRemote().sendText(MAPPER.writeValueAsString(msg));
        } catch (Exception e) {
            log.debug("ws send failed userId={}: {}", userId, e.getMessage());
        }
    }
}
