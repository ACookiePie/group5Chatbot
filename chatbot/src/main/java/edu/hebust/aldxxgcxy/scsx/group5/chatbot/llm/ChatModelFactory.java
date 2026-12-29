package edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm;

import com.openai.client.OpenAIClient;
import com.openai.client.OpenAIClientImpl;
import com.openai.core.ClientOptions;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.http.okhttp.SpringAiOpenAiHttpClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class ChatModelFactory {

    private static final int MAX_CACHE = 100;

    private final Map<String, ChatClient> cache = new ConcurrentHashMap<>();

    @Value("${app.llm.timeout-seconds:60}")
    private int timeoutSeconds;

    public ChatClient getClient(ModelConfig config) {
        String key = config.baseUrl() + "|" + config.apiKey() + "|" + config.model();
        ChatClient cached = cache.get(key);
        if (cached != null) {
            return cached;
        }
        ChatClient created = build(config);
        if (cache.size() >= MAX_CACHE) {
            cache.clear();
        }
        cache.put(key, created);
        log.info("chat client created, model={}, baseUrl={}", config.model(), config.baseUrl());
        return created;
    }

    public void clear() {
        cache.clear();
    }

    private ChatClient build(ModelConfig config) {
        Duration timeout = Duration.ofSeconds(timeoutSeconds);
        ClientOptions options = ClientOptions.builder()
                .httpClient(SpringAiOpenAiHttpClient.builder().timeout(timeout).build())
                .baseUrl(config.baseUrl())
                .apiKey(config.apiKey())
                .timeout(timeout)
                .maxRetries(0)
                .build();
        OpenAIClient client = new OpenAIClientImpl(options);
        ChatModel model = OpenAiChatModel.builder()
                .openAiClient(client)
                .openAiClientAsync(client.async())
                .options(OpenAiChatOptions.builder().model(config.model()).build())
                .build();
        return ChatClient.builder(model).build();
    }
}