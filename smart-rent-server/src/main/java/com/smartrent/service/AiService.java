package com.smartrent.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartrent.config.AiProperties;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.http.client.SimpleClientHttpRequestFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * AI 服务：仅提供自然语言找房解析和房源知识问答所需的大模型调用
 *
 * 设计要点：
 * 1. base-url / model / api-key 全部走配置（AiProperties），换 provider 只改配置。
 * 2. 业务层负责约束模型输出，AI 不直接查询数据库，也不生成系统标签。
 */
@Service
public class AiService {

    private final AiProperties aiProperties;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public AiService(AiProperties aiProperties) {
        this.aiProperties = aiProperties;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(aiProperties.getConnectTimeoutMs());
        factory.setReadTimeout(aiProperties.getReadTimeoutMs());
        this.restTemplate = new RestTemplate(factory);
    }

    public boolean isEnabled() {
        return aiProperties.isEnabled();
    }

    /**
     * 通用对话调用（OpenAI 兼容的 /chat/completions 接口）
     *
     * @return 模型回复文本；调用失败返回空串
     */
    public String chat(String system, String user) {
        try {
            Map<String, Object> body = new HashMap<>();
            body.put("model", aiProperties.getModel());
            List<Map<String, String>> messages = new ArrayList<>();
            messages.add(Map.of("role", "system", "content", system));
            messages.add(Map.of("role", "user", "content", user));
            body.put("messages", messages);
            body.put("temperature", 0.3);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(aiProperties.getApiKey());
            HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(body), headers);

            ResponseEntity<String> resp = restTemplate.postForEntity(
                    aiProperties.getBaseUrl() + "/chat/completions", entity, String.class);
            JsonNode root = objectMapper.readTree(resp.getBody());
            return root.path("choices").path(0).path("message").path("content").asText("");
        } catch (Exception e) {
            return "";
        }
    }
}
