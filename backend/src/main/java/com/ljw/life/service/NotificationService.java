package com.ljw.life.service;

import com.ljw.life.config.NotificationWebSocket;
import com.ljw.life.dto.NotifyMessage;
import com.ljw.life.entity.Notification;
import com.ljw.life.mapper.NotificationMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 通知中心：写库 + WebSocket 实时推送 + 已读管理
 * 各业务模块（日程到点/超支/健康规律/管家巡检/周报）统一走这里
 */
@Slf4j
@Service
public class NotificationService {

    private final NotificationMapper notificationMapper;
    private final MailService mailService;

    public NotificationService(NotificationMapper notificationMapper, MailService mailService) {
        this.notificationMapper = notificationMapper;
        this.mailService = mailService;
    }

    /**
     * 创建通知并实时推送（同时异步发一份邮件到用户邮箱）
     *
     * @param userId 用户
     * @param type   通知类型 schedule_due/budget_over/health_rule/butler_patrol/weekly_report
     * @param source 来源 system/butler
     */
    public void push(Long userId, String type, String title, String content, String source) {
        Notification n = new Notification();
        n.setUserId(userId);
        n.setType(type);
        n.setTitle(title);
        n.setContent(content);
        n.setSource(source == null ? "system" : source);
        notificationMapper.insert(n);
        int unread = notificationMapper.countUnread(userId);
        NotificationWebSocket.send(userId, new NotifyMessage(
                NotifyMessage.TYPE_NOTIFY, n.getId(), title, content, n.getSource(), unread));
        mailService.sendNotificationMail(userId, type, title, content);
        log.info("notification pushed userId={} type={}", userId, type);
    }

    public Map<String, Object> list(Long userId, int page) {
        List<Notification> list = notificationMapper.listByUser(userId, Math.max(page - 1, 0) * 20);
        Map<String, Object> data = new HashMap<>();
        data.put("list", list);
        data.put("unread", notificationMapper.countUnread(userId));
        data.put("hasMore", Math.max(page, 1) * 20L < notificationMapper.countByUser(userId));
        return data;
    }

    public void markRead(Long userId, Long id) {
        if (id == null) {
            notificationMapper.markAllRead(userId);
        } else {
            notificationMapper.markRead(id, userId);
        }
        NotificationWebSocket.send(userId, new NotifyMessage(
                NotifyMessage.TYPE_UNREAD, null, null, null, null, notificationMapper.countUnread(userId)));
    }

    public int unreadCount(Long userId) {
        return notificationMapper.countUnread(userId);
    }
}
