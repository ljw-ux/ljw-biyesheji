package com.ljw.life.controller;

import com.ljw.life.common.Result;
import com.ljw.life.dto.LoginRequest;
import com.ljw.life.dto.RegisterRequest;
import com.ljw.life.dto.UserVO;
import com.ljw.life.service.UserService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/register")
    public Result<Void> register(@Valid @RequestBody RegisterRequest req) {
        userService.register(req);
        return Result.ok();
    }

    @PostMapping("/login")
    public Result<Map<String, Object>> login(@Valid @RequestBody LoginRequest req) {
        return Result.ok(userService.login(req));
    }

    @GetMapping("/me")
    public Result<UserVO> me(@RequestAttribute("userId") Long userId) {
        return Result.ok(userService.me(userId));
    }

    /** 修改密码请求体 */
    public record ChangePasswordRequest(String oldPassword, String newPassword) {
    }

    @PutMapping("/password")
    public Result<Void> changePassword(@RequestAttribute("userId") Long userId,
                                       @RequestBody ChangePasswordRequest req) {
        userService.changePassword(userId, req.oldPassword(), req.newPassword());
        return Result.ok();
    }
}
