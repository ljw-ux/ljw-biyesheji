package com.ljw.life.controller;

import com.ljw.life.common.BizException;
import com.ljw.life.common.Result;
import com.ljw.life.dto.UserVO;
import com.ljw.life.entity.FileInfo;
import com.ljw.life.service.FileService;
import com.ljw.life.service.SettingsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 用户资料与设置
 */
@RestController
@RequestMapping("/api/user")
public class UserController {

    private final SettingsService settingsService;
    private final FileService fileService;

    public UserController(SettingsService settingsService, FileService fileService) {
        this.settingsService = settingsService;
        this.fileService = fileService;
    }

    @PutMapping("/profile")
    public Result<Void> updateProfile(@RequestAttribute("userId") Long userId,
                                      @RequestBody Map<String, String> body) {
        settingsService.updateProfile(userId, body.getOrDefault("email", ""));
        return Result.ok();
    }

    /** 更新头像：校验文件归属与业务类型后，把文件 id 记入 user.avatar */
    @PutMapping("/avatar")
    public Result<Void> updateAvatar(@RequestAttribute("userId") Long userId,
                                     @RequestBody Map<String, Object> body) {
        Object raw = body.get("fileId");
        if (raw == null) {
            throw new BizException("缺少头像文件");
        }
        long fileId;
        try {
            fileId = Long.parseLong(String.valueOf(raw));
        } catch (NumberFormatException e) {
            throw new BizException("头像文件标识不合法");
        }
        FileInfo f = fileService.locate(userId, fileId).info();
        if (!"avatar".equals(f.getBizType())) {
            throw new BizException("该文件不是头像类型");
        }
        settingsService.updateAvatar(userId, String.valueOf(fileId));
        return Result.ok();
    }

    @GetMapping("/settings")
    public Result<Map<String, Object>> getSettings(@RequestAttribute("userId") Long userId) {
        return Result.ok(settingsService.getSettings(userId));
    }

    @PutMapping("/settings")
    public Result<Void> saveSettings(@RequestAttribute("userId") Long userId,
                                     @RequestBody Map<String, Object> patch) {
        settingsService.saveSettings(userId, patch);
        return Result.ok();
    }
}
