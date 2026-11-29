package com.ljw.life.service;

import com.ljw.life.common.BizException;
import com.ljw.life.common.JwtUtil;
import com.ljw.life.dto.LoginRequest;
import com.ljw.life.dto.RegisterRequest;
import com.ljw.life.dto.UserVO;
import com.ljw.life.entity.ExpenseCategory;
import com.ljw.life.entity.User;
import com.ljw.life.mapper.ExpenseCategoryMapper;
import com.ljw.life.mapper.UserMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@Service
public class UserService {

    private final UserMapper userMapper;
    private final JwtUtil jwtUtil;
    private final StringRedisTemplate redisTemplate;
    private final ExpenseCategoryMapper categoryMapper;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public UserService(UserMapper userMapper, JwtUtil jwtUtil, StringRedisTemplate redisTemplate,
                       ExpenseCategoryMapper categoryMapper) {
        this.userMapper = userMapper;
        this.jwtUtil = jwtUtil;
        this.redisTemplate = redisTemplate;
        this.categoryMapper = categoryMapper;
    }

    /** 新用户默认收支分类 */
    private static final String[] DEFAULT_CATEGORIES = {"餐饮", "交通", "购物", "娱乐", "居住", "医疗", "其他"};

    @Transactional
    public void register(RegisterRequest req) {
        if (userMapper.findByUsername(req.getUsername()) != null) {
            throw new BizException("用户名已存在");
        }
        User user = new User();
        user.setUsername(req.getUsername());
        user.setPasswordHash(encoder.encode(req.getPassword()));
        user.setNickname(req.getNickname() == null ? req.getUsername() : req.getNickname());
        userMapper.insert(user);
        initDefaultCategories(user.getId());
    }

    /** 注册成功后初始化默认收支分类 */
    private void initDefaultCategories(Long userId) {
        for (int i = 0; i < DEFAULT_CATEGORIES.length; i++) {
            ExpenseCategory c = new ExpenseCategory();
            c.setUserId(userId);
            c.setName(DEFAULT_CATEGORIES[i]);
            c.setSort(i + 1);
            categoryMapper.insert(c);
        }
    }

    public Map<String, Object> login(LoginRequest req) {
        User user = userMapper.findByUsername(req.getUsername());
        if (user == null || !encoder.matches(req.getPassword(), user.getPasswordHash())) {
            throw new BizException("用户名或密码错误");
        }
        String token = jwtUtil.generate(user.getId(), user.getUsername());
        // 会话缓存：token -> userId，72 小时；同时维护用户会话集合供改密吊销
        redisTemplate.opsForValue().set("login:token:" + token,
                String.valueOf(user.getId()), Duration.ofHours(72));
        redisTemplate.opsForSet().add("user:tokens:" + user.getId(), token);
        Map<String, Object> data = new HashMap<>();
        data.put("token", token);
        data.put("user", UserVO.from(user));
        return data;
    }

    public UserVO me(Long userId) {
        User user = userMapper.findById(userId);
        if (user == null) {
            throw new BizException("用户不存在");
        }
        return UserVO.from(user);
    }

    /** 修改密码：校验旧密码，新密码 6-20 位 */
    public void changePassword(Long userId, String oldPassword, String newPassword) {
        User user = userMapper.findById(userId);
        if (user == null) {
            throw new BizException("用户不存在");
        }
        if (oldPassword == null || oldPassword.isBlank() || !encoder.matches(oldPassword, user.getPasswordHash())) {
            throw new BizException("原密码错误");
        }
        if (newPassword == null || newPassword.length() < 6 || newPassword.length() > 20) {
            throw new BizException("新密码长度需为 6-20 位");
        }
        if (encoder.matches(newPassword, user.getPasswordHash())) {
            throw new BizException("新密码不能与原密码相同");
        }
        userMapper.updatePassword(userId, encoder.encode(newPassword));
        revokeSessions(userId);
    }

    /** 吊销该用户全部登录会话：改密码后旧 token 立即失效，需重新登录 */
    private void revokeSessions(Long userId) {
        String setKey = "user:tokens:" + userId;
        java.util.Set<String> tokens = redisTemplate.opsForSet().members(setKey);
        if (tokens != null) {
            for (String t : tokens) {
                redisTemplate.delete("login:token:" + t);
            }
        }
        redisTemplate.delete(setKey);
    }
}
