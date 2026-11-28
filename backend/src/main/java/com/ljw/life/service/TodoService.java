package com.ljw.life.service;

import com.ljw.life.common.BizException;
import com.ljw.life.entity.Todo;
import com.ljw.life.mapper.TodoMapper;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class TodoService {

    private final TodoMapper todoMapper;

    public TodoService(TodoMapper todoMapper) {
        this.todoMapper = todoMapper;
    }

    public Todo create(Long userId, Todo t) {
        t.setUserId(userId);
        if (t.getPriority() == null) {
            t.setPriority(1);
        }
        if (t.getSortOrder() == null) {
            t.setSortOrder(0);
        }
        t.setStatus(0);
        todoMapper.insert(t);
        return todoMapper.findById(t.getId(), userId);
    }

    public Todo update(Long userId, Long id, Todo t) {
        Todo old = require(userId, id);
        t.setId(old.getId());
        t.setUserId(userId);
        t.setStatus(old.getStatus());
        todoMapper.update(t);
        return todoMapper.findById(id, userId);
    }

    public Todo toggle(Long userId, Long id) {
        Todo t = require(userId, id);
        int next = t.getStatus() != null && t.getStatus() == 1 ? 0 : 1;
        todoMapper.updateStatus(id, userId, next);
        return todoMapper.findById(id, userId);
    }

    public void delete(Long userId, Long id) {
        require(userId, id);
        todoMapper.delete(id, userId);
    }

    public List<Todo> list(Long userId, Integer status) {
        return todoMapper.listByUser(userId, status);
    }

    /** 页内完成度概览 */
    public Map<String, Object> stats(Long userId) {
        Map<String, Object> raw = todoMapper.countStats(userId);
        long total = raw.get("total") == null ? 0 : ((Number) raw.get("total")).longValue();
        long done = raw.get("done") == null ? 0 : ((Number) raw.get("done")).longValue();
        Map<String, Object> data = new HashMap<>();
        data.put("total", total);
        data.put("done", done);
        data.put("undone", total - done);
        data.put("rate", total == 0 ? 0 : Math.round(done * 1000.0 / total) / 10.0);
        return data;
    }

    private Todo require(Long userId, Long id) {
        Todo t = todoMapper.findById(id, userId);
        if (t == null) {
            throw new BizException("待办不存在");
        }
        return t;
    }
}
