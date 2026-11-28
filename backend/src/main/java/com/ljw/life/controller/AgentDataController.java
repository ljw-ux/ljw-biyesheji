package com.ljw.life.controller;

import com.ljw.life.common.BizException;
import com.ljw.life.common.Result;
import com.ljw.life.dto.ChatRequest;
import com.ljw.life.dto.ChatResponse;
import com.ljw.life.mapper.UserMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 内部数据接口：供 AI 服务（生活管家）回调读取真实数据。
 * 使用 X-Service-Token 服务间鉴权，不走 JWT。
 */
@Slf4j
@RestController
@RequestMapping("/api/agent")
public class AgentDataController {

    private final String serviceToken;
    private final UserMapper userMapper;
    private final StringRedisTemplate redisTemplate;

    public AgentDataController(@Value("${life.service-token}") String serviceToken,
                               UserMapper userMapper,
                               StringRedisTemplate redisTemplate) {
        this.serviceToken = serviceToken;
        this.userMapper = userMapper;
        this.redisTemplate = redisTemplate;
    }

    /** 服务探活：验证 DB / Redis / 服务令牌 */
    @GetMapping("/data/health")
    public Result<Map<String, Object>> health(@RequestHeader("X-Service-Token") String token) {
        checkToken(token);
        Map<String, Object> info = new LinkedHashMap<>();
        try {
            userMapper.findByUsername("__health_check__");
            info.put("db", "up");
        } catch (Exception e) {
            info.put("db", "down: " + e.getMessage());
        }
        try {
            redisTemplate.opsForValue().set("health:ping", "pong", java.time.Duration.ofSeconds(10));
            info.put("redis", "pong".equals(redisTemplate.opsForValue().get("health:ping")) ? "up" : "down");
        } catch (Exception e) {
            info.put("redis", "down: " + e.getMessage());
        }
        info.put("ai-caller", "ok");
        return Result.ok(info);
    }

    private void checkToken(String token) {
        if (!serviceToken.equals(token)) {
            throw new BizException(401, "服务令牌无效");
        }
    }
}
