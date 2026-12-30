package com.smartrent.service;

import com.smartrent.entity.Knowledge;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * RAG 回答生成器：配置 API Key 时使用大模型基于上下文生成回答，
 * 未配置时按顺序拼接知识答案；无知识或模型判断信息不足时返回 null。
 */
@Component
public class DirectAnswerGenerator implements AnswerGenerator {

    private final AiService aiService;

    public DirectAnswerGenerator(AiService aiService) {
        this.aiService = aiService;
    }

    @Override
    public String generate(String question, List<Knowledge> context) {
        if (context == null || context.isEmpty()) {
            return null;
        }
        StringBuilder contextText = new StringBuilder();
        for (int i = 0; i < context.size(); i++) {
            if (i > 0) {
                contextText.append("\n");
            }
            contextText.append("问题：").append(context.get(i).getQuestion())
                    .append("\n答案：").append(context.get(i).getAnswer());
        }
        if (aiService.isEnabled()) {
            String system = "你是租房系统的知识库问答助手。只能依据提供的知识回答，禁止编造房源信息。"
                    + "如果知识不足以回答，必须只输出：信息不足，请联系房东补充。";
            String answer = aiService.chat(system,
                    "租客问题：" + question + "\n知识库内容：\n" + contextText);
            if (answer != null && !answer.isBlank() && !answer.contains("信息不足")) {
                return answer.trim();
            }
            return null;
        }
        StringBuilder fallback = new StringBuilder();
        for (Knowledge knowledge : context) {
            if (fallback.length() > 0) {
                fallback.append("\n");
            }
            fallback.append(knowledge.getAnswer());
        }
        return fallback.toString();
    }
}
