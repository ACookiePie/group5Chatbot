package edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.dialog.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm.ChatModelFactory;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm.ModelConfig;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import reactor.core.publisher.Flux;

class SpringAiChatModelGatewayTest {

    @Test
    void mapsStreamedTextAndUsageThroughChatClient() {
        AtomicReference<Prompt> captured = new AtomicReference<>();
        ChatModel model = new ChatModel() {
            @Override
            public ChatResponse call(Prompt prompt) {
                throw new UnsupportedOperationException();
            }

            @Override
            public Flux<ChatResponse> stream(Prompt prompt) {
                captured.set(prompt);
                ChatResponse first = new ChatResponse(
                        List.of(new Generation(new AssistantMessage("你"))),
                        ChatResponseMetadata.builder().usage(usage(3, 0)).build());
                ChatResponse second = new ChatResponse(
                        List.of(new Generation(new AssistantMessage("好"))),
                        ChatResponseMetadata.builder().usage(usage(0, 5)).build());
                return Flux.just(first, second);
            }
        };
        ChatClient client = ChatClient.builder(model).build();
        ChatModelFactory factory = new ChatModelFactory() {
            @Override
            public ChatClient getClient(ModelConfig config) {
                return client;
            }
        };
        SpringAiChatModelGateway gateway = new SpringAiChatModelGateway(factory);
        ModelConfig config = new ModelConfig("https://example.invalid/v1", "test-key", "test-model");
        List<ChatGatewayChunk> chunks = gateway.stream(new ChatGatewayRequest(config, "系统提示",
                List.of(new UserMessage("你好")), List.of(), Map.of("userId", 1L))).collectList().block();

        assertNotNull(chunks);
        assertEquals(2, chunks.size());
        assertEquals("你", chunks.get(0).content());
        assertEquals(3, chunks.get(0).promptTokens());
        assertEquals(0, chunks.get(0).completionTokens());
        assertEquals("好", chunks.get(1).content());
        assertEquals(0, chunks.get(1).promptTokens());
        assertEquals(5, chunks.get(1).completionTokens());
        Prompt prompt = captured.get();
        assertNotNull(prompt);
        assertNotNull(prompt.getSystemMessage());
        assertEquals("系统提示", prompt.getSystemMessage().getText());
        assertNotNull(prompt.getUserMessage());
        assertEquals("你好", prompt.getUserMessage().getText());
    }

    private static Usage usage(Integer prompt, Integer completion) {
        return new Usage() {
            @Override
            public Integer getPromptTokens() {
                return prompt;
            }

            @Override
            public Integer getCompletionTokens() {
                return completion;
            }

            @Override
            public Object getNativeUsage() {
                return null;
            }
        };
    }
}
