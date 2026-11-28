package com.ljw.life.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ljw.life.common.BizException;
import com.ljw.life.entity.ReminderRule;
import com.ljw.life.mapper.ReminderRuleMapper;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * 提醒规则：设置页手动管理 + 生活管家对话式创建共用
 */
@Service
public class ReminderRuleService {

    private final ReminderRuleMapper mapper;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public ReminderRuleService(ReminderRuleMapper mapper) {
        this.mapper = mapper;
    }

    public Long create(Long userId, String type, Object config, boolean enabled) {
        validateType(type);
        ReminderRule r = new ReminderRule();
        r.setUserId(userId);
        r.setType(type);
        r.setConfig(toJson(config));
        r.setEnabled(enabled);
        mapper.insert(r);
        return r.getId();
    }

    public List<ReminderRule> list(Long userId) {
        return mapper.listByUser(userId);
    }

    public void update(Long userId, Long id, String type, Object config, boolean enabled) {
        validateType(type);
        ReminderRule r = mapper.findById(id, userId);
        if (r == null) {
            throw new BizException("规则不存在");
        }
        r.setType(type);
        r.setConfig(toJson(config));
        r.setEnabled(enabled);
        mapper.update(r);
    }

    public void delete(Long userId, Long id) {
        mapper.delete(id, userId);
    }

    private void validateType(String type) {
        if (type == null || !List.of("budget", "health", "custom").contains(type)) {
            throw new BizException("规则类型无效");
        }
    }

    private String toJson(Object config) {
        try {
            return objectMapper.writeValueAsString(config == null ? Map.of() : config);
        } catch (Exception e) {
            throw new BizException("规则配置格式错误");
        }
    }
}
