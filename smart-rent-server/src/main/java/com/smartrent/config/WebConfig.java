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
        // 生产环境前端通过 nginx 反代同源访问，但浏览器仍会带 Origin 头，
        // 若只允许单一 origin（如开发端口 5173）会误拒其它端口（如 18080）返回 403。
        // 这里放开 localhost/127.0.0.1 任意端口与常见局域网网段，实际安全由 JWT 鉴权保证。
        registry.addMapping("/**")
                .allowedOriginPatterns(frontendOrigin,
                        "http://localhost:*",
                        "http://127.0.0.1:*",
                        "http://192.168.*.*",
                        "http://10.*.*.*",
                        "http://172.16.*.*")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .maxAge(3600);
    }
}
