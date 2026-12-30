package edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.dialog.service;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm.ChatModelFactory;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm.ModelConfig;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

@Component
@RequiredArgsConstructor
public class SpringAiChatModelGateway implements ChatModelGateway {

    private final ChatModelFactory chatModelFactory;

    @Override
    public Flux<ChatGatewayChunk> stream(ChatGatewayRequest request) {
        ChatClient client = chatModelFactory.getClient(request.config());
        ChatClient.ChatClientRequestSpec spec = client.prompt()
                .system(request.systemPrompt())
                .messages(request.messages());
        List<ToolCallback> callbacks = request.toolCallbacks();
        if (callbacks != null && !callbacks.isEmpty()) {
            spec.toolCallbacks(callbacks.toArray(new ToolCallback[0]));
        }
        if (request.toolContext() != null && !request.toolContext().isEmpty()) {
            spec.toolContext(request.toolContext());
        }
        return spec.stream().chatResponse().map(this::toChunk);
    }

    private ChatGatewayChunk toChunk(ChatResponse response) {
        String content = null;
        if (response != null && response.getResult() != null && response.getResult().getOutput() != null) {
            content = response.getResult().getOutput().getText();
        }
        Integer promptTokens = null;
        Integer completionTokens = null;
        if (response != null && response.getMetadata() != null) {
            Usage usage = response.getMetadata().getUsage();
            if (usage != null) {
                promptTokens = usage.getPromptTokens();
                completionTokens = usage.getCompletionTokens();
            }
        }
        return new ChatGatewayChunk(content, promptTokens, completionTokens);
    }
}
