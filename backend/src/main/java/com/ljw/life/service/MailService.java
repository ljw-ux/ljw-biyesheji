package com.ljw.life.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ljw.life.entity.User;
import com.ljw.life.mapper.UserMapper;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * 通知邮件推送：系统内通知产生时同步一份到用户邮箱
 * 异步执行 + 失败静默，保证不影响站内通知主流程；未配置授权码时降级为日志模拟
 */
@Slf4j
@Service
public class MailService {

    private final UserMapper userMapper;
    private final JavaMailSender mailSender;
    private final ObjectMapper mapper = new ObjectMapper();

    @Value("${life.mail.enabled:false}")
    private boolean enabled;

    @Value("${life.mail.from-name:个人生活管理系统}")
    private String fromName;

    @Value("${spring.mail.username:}")
    private String fromAddress;

    public MailService(UserMapper userMapper, JavaMailSender mailSender) {
        this.userMapper = userMapper;
        this.mailSender = mailSender;
    }

    /** 通知邮件：按用户邮件偏好过滤（privacy_settings.mail_notify，缺省 true），正文为简单 HTML */
    @Async
    public void sendNotificationMail(Long userId, String type, String title, String content) {
        try {
            User u = userMapper.findById(userId);
            String to = u == null ? null : u.getEmail();
            if (to == null || to.isBlank()) {
                log.info("mail skipped: user {} has no email", userId);
                return;
            }
            if (!mailNotifyEnabled(u, type)) {
                log.info("mail skipped by user preference: userId={} type={}", userId, type);
                return;
            }
            if (!enabled) {
                log.info("mail disabled, simulated send to={} title={}", to, title);
                return;
            }
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
            helper.setFrom(fromAddress, fromName);
            helper.setTo(to);
            helper.setSubject("【个人生活管理系统】" + title);
            helper.setText(buildHtml(title, content), true);
            mailSender.send(message);
            log.info("mail sent to={} title={}", to, title);
        } catch (Exception e) {
            // 邮件是通知的副本，失败不能影响站内通知主流程
            log.error("mail send failed userId={}", userId, e);
        }
    }

    /** 邮件偏好：privacy_settings.mail_notify.<type> 为 false 时跳过；未配置默认接收 */
    private boolean mailNotifyEnabled(User u, String type) {
        try {
            String json = u.getPrivacySettings();
            if (json == null || json.isBlank()) return true;
            JsonNode node = mapper.readTree(json).path("mail_notify").path(type);
            return !node.isBoolean() || node.asBoolean(true);
        } catch (Exception e) {
            return true;
        }
    }

    private String buildHtml(String title, String content) {
        String paragraphs = content == null ? "" : content
                .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\r\n", "\n")
                .replaceAll("\n+", "</p><p style=\"margin:6px 0;\">");
        return """
                <div style="max-width:560px;margin:0 auto;font-family:'Microsoft YaHei',Arial,sans-serif;color:#333;">
                  <div style="background:linear-gradient(135deg,#667eea,#764ba2);color:#fff;padding:18px 24px;border-radius:10px 10px 0 0;">
                    <h2 style="margin:0;font-size:18px;">%s</h2>
                  </div>
                  <div style="border:1px solid #eee;border-top:none;padding:20px 24px;border-radius:0 0 10px 10px;">
                    <p style="margin:6px 0;">%s</p>
                    <p style="margin:16px 0 0;color:#999;font-size:12px;">此邮件由 %s 自动发送，请勿直接回复</p>
                  </div>
                </div>
                """.formatted(escape(title), paragraphs, fromName);
    }

    private String escape(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
