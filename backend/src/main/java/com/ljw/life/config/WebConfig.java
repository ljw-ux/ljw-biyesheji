package com.ljw.life.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final JwtInterceptor jwtInterceptor;

    public WebConfig(JwtInterceptor jwtInterceptor) {
        this.jwtInterceptor = jwtInterceptor;
    }

    /** 前端 SPA 页面路由（构建产物由 Spring Boot 静态托管，history 模式需要 forward 兜底） */
    private static final List<String> SPA_PAGES = List.of(
            "/", "/index.html", "/login", "/dashboard", "/schedule", "/diary",
            "/expense", "/health", "/stats", "/ai", "/profile");

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(jwtInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns("/api/auth/login", "/api/auth/register", "/api/agent/**", "/error")
                .excludePathPatterns(SPA_PAGES)
                .excludePathPatterns("/assets/**", "/favicon.ico");
    }

    /** SPA 路由兜底：单段无点路径（页面路由）forward 到 index.html，解决刷新 404 */
    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addViewController("/{path:[a-z-]+}").setViewName("forward:/index.html");
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOriginPatterns("*")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true);
    }
}
