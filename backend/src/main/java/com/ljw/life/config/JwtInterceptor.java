package com.ljw.life.config;

import com.ljw.life.common.JwtUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * JWT 登录拦截器：校验 Authorization: Bearer <token>，
 * 并校验 Redis 登录会话存在（改密码/登出后旧 token 立即失效）
 */
@Component
public class JwtInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;
    private final StringRedisTemplate redisTemplate;

    public JwtInterceptor(JwtUtil jwtUtil, StringRedisTemplate redisTemplate) {
        this.jwtUtil = jwtUtil;
        this.redisTemplate = redisTemplate;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String token = null;
        String auth = request.getHeader("Authorization");
        if (auth != null && auth.startsWith("Bearer ")) {
            token = auth.substring(7);
        } else {
            // 兜底：允许 query 参数携带 token（供 <img> 等无法设置请求头的场景加载文件）
            token = request.getParameter("token");
        }
        if (token == null || token.isBlank()) {
            response.setStatus(401);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"code\":401,\"msg\":\"未登录或登录已过期\"}");
            return false;
        }
        try {
            Long userId = jwtUtil.parseUserId(token);
        } catch (Exception e) {
            response.setStatus(401);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"code\":401,\"msg\":\"token无效\"}");
            return false;
        }
        try {
            if (Boolean.FALSE.equals(redisTemplate.hasKey("login:token:" + token))) {
                response.setStatus(401);
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write("{\"code\":401,\"msg\":\"登录已失效，请重新登录\"}");
                return false;
            }
        } catch (Exception e) {
            // Redis 异常时放行 JWT 校验，避免缓存故障导致全站不可用
        }
        request.setAttribute("userId", jwtUtil.parseUserId(token));
        return true;
    }
}
