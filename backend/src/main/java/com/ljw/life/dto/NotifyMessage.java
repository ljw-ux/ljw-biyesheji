package com.ljw.life.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * WebSocket 推送的通知消息体
 */
@Data
@AllArgsConstructor
public class NotifyMessage {

    public static final String TYPE_NOTIFY = "notify";
    public static final String TYPE_UNREAD = "unread";

    private String type;
    private Long id;
    private String title;
    private String content;
    private String source;
    private Integer unread;
}
