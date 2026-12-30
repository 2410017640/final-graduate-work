package com.smartrent.common;

import cn.hutool.jwt.JWTUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * JWT 令牌工具类：生成令牌、解析令牌
 * 令牌里只放 用户ID、用户名、角色，不放密码
 */
@Component
public class JwtUtil {

    private final byte[] secret;

    public JwtUtil(@Value("${security.jwt.secret}") String secret) {
        if (secret == null || secret.isBlank() || secret.length() < 32) {
            throw new IllegalStateException("security.jwt.secret 必须通过配置提供，且长度至少为 32 个字符");
        }
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
    }

    /** 令牌有效期：7 天（毫秒） */
    private static final long EXPIRE_MILLIS = 7 * 24 * 60 * 60 * 1000L;

    /**
     * 生成令牌
     */
    public String createToken(Long userId, String username, String role) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("userId", userId);
        payload.put("username", username);
        payload.put("role", role);
        payload.put("exp", System.currentTimeMillis() + EXPIRE_MILLIS);
        return JWTUtil.createToken(payload, secret);
    }

    /**
     * 解析令牌，返回载荷；令牌无效或过期返回 null
     */
    public Map<String, Object> parseToken(String token) {
        try {
            if (!JWTUtil.verify(token, secret)) {
                return null;
            }
            Map<String, Object> payloads = JWTUtil.parseToken(token).getPayloads();
            Object expire = payloads.get("exp");
            if (expire == null || Long.parseLong(expire.toString()) < System.currentTimeMillis()) {
                return null;
            }
            return payloads;
        } catch (Exception e) {
            return null;
        }
    }

}
