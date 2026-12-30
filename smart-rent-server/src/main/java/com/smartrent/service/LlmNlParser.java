package com.smartrent.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartrent.dto.FilterCondition;
import com.smartrent.entity.Tag;
import com.smartrent.mapper.TagMapper;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 优先使用大模型解析自然语言找房条件，失败时回退到规则解析器。 */
@Primary
@Component
public class LlmNlParser implements NlParser {

    private final AiService aiService;
    private final RuleNlParser ruleParser;
    private final TagMapper tagMapper;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public LlmNlParser(AiService aiService, RuleNlParser ruleParser, TagMapper tagMapper) {
        this.aiService = aiService;
        this.ruleParser = ruleParser;
        this.tagMapper = tagMapper;
    }

    @Override
    public FilterCondition parse(String query) {
        FilterCondition fallback = ruleParser.parse(query);
        if (!aiService.isEnabled() || query == null || query.isBlank()) {
            return fallback;
        }
        try {
            List<Tag> tags = tagMapper.selectList(null);
            String tagNames = tags.stream().map(Tag::getName).reduce((a, b) -> a + "、" + b).orElse("");
            String system = "你是租房需求解析器，只输出 JSON，不要输出解释。"
                    + "JSON字段为 tagNames(数组)、roomCount(整数)、minRent(数字)、maxRent(数字)、minArea(数字)、keyword(字符串)。"
                    + "tagNames 只能从标签库中选择。无法识别的字段使用 null 或空数组。";
            String user = "标签库：" + tagNames + "\n租客需求：" + query;
            String response = aiService.chat(system, user);
            JsonNode root = objectMapper.readTree(stripMarkdown(response));
            FilterCondition parsed = new FilterCondition();
            parsed.setRoomCount(integer(root, "roomCount"));
            parsed.setMinRent(decimal(root, "minRent"));
            parsed.setMaxRent(decimal(root, "maxRent"));
            parsed.setMinArea(decimal(root, "minArea"));
            parsed.setKeyword(text(root, "keyword"));
            parsed.setTagIds(resolveTagIds(root.path("tagNames"), tags));
            if (parsed.getTagIds().isEmpty() && parsed.getRoomCount() == null
                    && parsed.getMinRent() == null && parsed.getMaxRent() == null
                    && parsed.getMinArea() == null && parsed.getKeyword() == null) {
                return fallback;
            }
            return parsed;
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private List<Long> resolveTagIds(JsonNode names, List<Tag> tags) {
        Map<String, Long> tagMap = new HashMap<>();
        for (Tag tag : tags) {
            tagMap.put(tag.getName(), tag.getId());
        }
        List<Long> result = new ArrayList<>();
        if (names.isArray()) {
            for (JsonNode name : names) {
                Long id = tagMap.get(name.asText());
                if (id != null) {
                    result.add(id);
                }
            }
        }
        return result;
    }

    private Integer integer(JsonNode root, String field) {
        return root.path(field).isNumber() ? root.path(field).asInt() : null;
    }

    private BigDecimal decimal(JsonNode root, String field) {
        return root.path(field).isNumber() ? root.path(field).decimalValue() : null;
    }

    private String text(JsonNode root, String field) {
        return root.path(field).isTextual() ? root.path(field).asText().trim() : null;
    }

    private String stripMarkdown(String response) {
        if (response == null) {
            return "{}";
        }
        return response.replace("```json", "").replace("```", "").trim();
    }
}
