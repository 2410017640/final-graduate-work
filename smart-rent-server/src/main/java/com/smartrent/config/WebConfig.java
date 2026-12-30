package com.smartrent.config;

import com.smartrent.common.AuthInterceptor;
import com.smartrent.common.JwtUtil;
import com.smartrent.mapper.UserMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web 配置：注册登录拦截器、白名单、跨域 CORS
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final JwtUtil jwtUtil;
    private final String frontendOrigin;
    private final UserMapper userMapper;

    public WebConfig(JwtUtil jwtUtil,
                     UserMapper userMapper,
                     @Value("${app.frontend-origin:http://localhost:5173}") String frontendOrigin) {
        this.jwtUtil = jwtUtil;
        this.userMapper = userMapper;
        this.frontendOrigin = frontendOrigin;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new AuthInterceptor(jwtUtil, userMapper))
                // 拦截所有接口
                .addPathPatterns("/**")
                // 白名单：只有注册和登录不需要登录
                .excludePathPatterns(
                        "/user/register",
                        "/user/login"
                );
    }

    /** 允许前端跨域访问（前端用 Vite 代理时其实不需要，这里作兜底） */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOrigins(frontendOrigin)
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .maxAge(3600);
    }
}
