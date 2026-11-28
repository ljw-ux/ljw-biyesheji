package com.ljw.life.controller;

import com.ljw.life.common.Result;
import com.ljw.life.entity.Diary;
import com.ljw.life.service.DiaryService;
import jakarta.validation.constraints.NotBlank;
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
@RequestMapping("/api/diaries")
public class DiaryController {

    private final DiaryService diaryService;

    public DiaryController(DiaryService diaryService) {
        this.diaryService = diaryService;
    }

    public record DiaryRequest(@NotBlank(message = "标题不能为空") String title,
                               @NotBlank(message = "内容不能为空") String contentHtml) {
    }

    @PostMapping
    public Result<Diary> create(@RequestAttribute("userId") Long userId,
                                @RequestBody DiaryRequest req) {
        return Result.ok(diaryService.create(userId, req.title(), req.contentHtml()));
    }

    @PutMapping("/{id}")
    public Result<Diary> update(@RequestAttribute("userId") Long userId,
                                @PathVariable Long id,
                                @RequestBody DiaryRequest req) {
        return Result.ok(diaryService.update(userId, id, req.title(), req.contentHtml()));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@RequestAttribute("userId") Long userId, @PathVariable Long id) {
        diaryService.delete(userId, id);
        return Result.ok();
    }

    /** 详情（含 HTML） */
    @GetMapping("/{id}")
    public Result<Diary> detail(@RequestAttribute("userId") Long userId, @PathVariable Long id) {
        return Result.ok(diaryService.findById(userId, id));
    }

    /** 列表 / 关键词检索（不含 HTML，减小响应） */
    @GetMapping
    public Result<List<Diary>> list(@RequestAttribute("userId") Long userId,
                                    @RequestParam(required = false) String keyword) {
        return Result.ok(diaryService.search(userId, keyword));
    }
}
