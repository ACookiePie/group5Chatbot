package edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.dialog.service;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm.ModelConfig;
import java.util.List;
import java.util.Map;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.tool.ToolCallback;

public record ChatGatewayRequest(ModelConfig config, String systemPrompt, List<Message> messages,
                                 List<ToolCallback> toolCallbacks, Map<String, Object> toolContext) {
}
