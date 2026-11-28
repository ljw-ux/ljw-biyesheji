package com.ljw.life.controller;

import com.ljw.life.common.Result;
import com.ljw.life.dto.UserVO;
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

    public UserController(SettingsService settingsService) {
        this.settingsService = settingsService;
    }

    @PutMapping("/profile")
    public Result<Void> updateProfile(@RequestAttribute("userId") Long userId,
                                      @RequestBody Map<String, String> body) {
        settingsService.updateProfile(userId,
                body.getOrDefault("nickname", ""),
                body.getOrDefault("email", ""));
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
