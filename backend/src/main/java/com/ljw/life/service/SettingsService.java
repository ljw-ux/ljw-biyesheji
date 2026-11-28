package com.ljw.life.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ljw.life.common.BizException;
import com.ljw.life.entity.User;
import com.ljw.life.mapper.UserMapper;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 用户资料与设置（privacy_settings JSON 统一承载：AI 隐私授权 / 健康阈值 / 管家服务配置）
 */
@Service
public class SettingsService {

    private final UserMapper userMapper;
    private final ObjectMapper mapper = new ObjectMapper();

    public SettingsService(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    public void updateProfile(Long userId, String nickname, String email) {
        userMapper.updateProfile(userId, nickname, email);
    }

    public void updateAvatar(Long userId, String avatarPath) {
        userMapper.updateAvatar(userId, avatarPath);
    }

    public Map<String, Object> getSettings(Long userId) {
        User user = userMapper.findById(userId);
        if (user == null) {
            throw new BizException("用户不存在");
        }
        String json = user.getPrivacySettings();
        if (json == null || json.isBlank()) {
            return new LinkedHashMap<>();
        }
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> map = mapper.readValue(json, Map.class);
            return map == null ? new LinkedHashMap<>() : map;
        } catch (Exception e) {
            return new LinkedHashMap<>();
        }
    }

    /** 深合并保存：只更新传入的键，保留其余配置 */
    public void saveSettings(Long userId, Map<String, Object> patch) {
        Map<String, Object> current = getSettings(userId);
        deepMerge(current, patch);
        try {
            userMapper.updatePrivacySettings(userId, mapper.writeValueAsString(current));
        } catch (Exception e) {
            throw new BizException("设置保存失败");
        }
    }

    @SuppressWarnings("unchecked")
    private void deepMerge(Map<String, Object> base, Map<String, Object> patch) {
        for (Map.Entry<String, Object> e : patch.entrySet()) {
            Object v = e.getValue();
            if (v instanceof Map && base.get(e.getKey()) instanceof Map) {
                deepMerge((Map<String, Object>) base.get(e.getKey()), (Map<String, Object>) v);
            } else {
                base.put(e.getKey(), v);
            }
        }
    }
}
