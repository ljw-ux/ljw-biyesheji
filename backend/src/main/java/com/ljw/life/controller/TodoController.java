package com.ljw.life.controller;

import com.ljw.life.common.Result;
import com.ljw.life.dto.TodoRequest;
import com.ljw.life.entity.Todo;
import com.ljw.life.service.TodoService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/todos")
public class TodoController {

    private final TodoService todoService;

    public TodoController(TodoService todoService) {
        this.todoService = todoService;
    }

    @PostMapping
    public Result<Todo> create(@RequestAttribute("userId") Long userId,
                               @Valid @RequestBody TodoRequest req) {
        Todo t = new Todo();
        t.setTitle(req.getTitle());
        t.setPriority(req.getPriority());
        t.setDueDate(req.getDueDate());
        t.setSortOrder(req.getSortOrder());
        return Result.ok(todoService.create(userId, t));
    }

    @PutMapping("/{id}")
    public Result<Todo> update(@RequestAttribute("userId") Long userId,
                               @PathVariable Long id,
                               @Valid @RequestBody TodoRequest req) {
        Todo t = new Todo();
        t.setTitle(req.getTitle());
        t.setPriority(req.getPriority());
        t.setDueDate(req.getDueDate());
        t.setSortOrder(req.getSortOrder());
        return Result.ok(todoService.update(userId, id, t));
    }

    /** 切换完成状态 */
    @PutMapping("/{id}/toggle")
    public Result<Todo> toggle(@RequestAttribute("userId") Long userId, @PathVariable Long id) {
        return Result.ok(todoService.toggle(userId, id));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@RequestAttribute("userId") Long userId, @PathVariable Long id) {
        todoService.delete(userId, id);
        return Result.ok();
    }

    /** status 不传返回全部 */
    @GetMapping
    public Result<List<Todo>> list(@RequestAttribute("userId") Long userId,
                                   @RequestParam(required = false) Integer status) {
        return Result.ok(todoService.list(userId, status));
    }

    /** 完成度概览 */
    @GetMapping("/stats")
    public Result<Map<String, Object>> stats(@RequestAttribute("userId") Long userId) {
        return Result.ok(todoService.stats(userId));
    }
}
