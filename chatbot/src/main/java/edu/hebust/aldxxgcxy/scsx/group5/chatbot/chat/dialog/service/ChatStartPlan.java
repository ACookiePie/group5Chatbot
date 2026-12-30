package edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.dialog.service;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm.ModelConfig;
import java.util.List;

/** 预校验通过后的对话执行计划，SSE 建立前完成鉴权/模型/图片校验。 */
public record ChatStartPlan(Long userId, Long sessionId, String model, ModelConfig config,
                            String content, List<String> imageUrls, Mode mode, Long anchorMessageId) {
    public enum Mode { CHAT, REGENERATE, EDIT }
}
