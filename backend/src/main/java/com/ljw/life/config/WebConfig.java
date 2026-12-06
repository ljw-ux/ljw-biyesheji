package com.ljw.life.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.time.Duration;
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
        // HTML 入口禁缓存：保证发新版后浏览器立即拿到新 index（assets 带 hash 由 365 天缓存加速）
        registry.addInterceptor(new org.springframework.web.servlet.HandlerInterceptor() {
            @Override
            public boolean preHandle(jakarta.servlet.http.HttpServletRequest request,
                                     jakarta.servlet.http.HttpServletResponse response, Object handler) {
                response.setHeader("Cache-Control", "no-cache");
                return true;
            }
        }).addPathPatterns(SPA_PAGES);
    }

    /** 带内容 hash 的静态资源缓存一年，二次访问不再重新下载大体积 JS/CSS */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/assets/**")
                .addResourceLocations("classpath:/static/assets/")
                .setCacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic());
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

    /** 注册 ResourceRegion 序列化器：/api/file/{id} 的 Range 分片（206）响应体需要它写出 */
    @Override
    public void extendMessageConverters(List<org.springframework.http.converter.HttpMessageConverter<?>> converters) {
        converters.add(new org.springframework.http.converter.ResourceRegionHttpMessageConverter());
    }
}
