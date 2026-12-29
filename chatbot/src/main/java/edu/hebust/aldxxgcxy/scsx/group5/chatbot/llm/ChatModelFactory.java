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
    private static final int MAX_TOKENS_LIMIT = 32768;

    private final Map<String, ChatClient> cache = new ConcurrentHashMap<>();

    @Value("${app.llm.timeout-seconds:60}")
    private int timeoutSeconds;

    public ChatClient getClient(ModelConfig config) {
        String key = config.personal() + "|" + config.baseUrl() + "|" + config.apiKey() + "|" + config.model() + "|"
                + (config.params() == null ? "" : config.params().toString());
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
        var transport = SpringAiOpenAiHttpClient.builder().timeout(timeout);
        if (config.personal()) {
            var restricted = PublicEndpoint.client(timeout);
            transport.interceptor(chain -> {
                if (!chain.request().url().isHttps()) throw new java.io.IOException("HTTPS required");
                // Literal IPs can skip OkHttp's DNS hook. Validate the final normalized host too.
                PublicEndpoint.resolve(chain.request().url().host());
                return restricted.newCall(chain.request()).execute();
            });
        }
        ClientOptions options = ClientOptions.builder()
                .httpClient(transport.build())
                .baseUrl(config.baseUrl())
                .apiKey(config.apiKey())
                .timeout(timeout)
                .maxRetries(0)
                .build();
        OpenAIClient client = new OpenAIClientImpl(options);
        ChatModel model = OpenAiChatModel.builder()
                .openAiClient(client)
                .openAiClientAsync(client.async())
                .options(buildOptions(config))
                .build();
        return ChatClient.builder(model).build();
    }

    private OpenAiChatOptions buildOptions(ModelConfig config) {
        OpenAiChatOptions.Builder builder = OpenAiChatOptions.builder().model(config.model());
        ModelParams params = config.params();
        if (params != null) {
            if (params.temperature() != null && params.temperature() >= 0 && params.temperature() <= 2) {
                builder.temperature(params.temperature());
            }
            if (params.maxTokens() != null && params.maxTokens() > 0) {
                builder.maxTokens(Math.min(params.maxTokens(), MAX_TOKENS_LIMIT));
            }
            if (params.reasoningEffort() != null && !params.reasoningEffort().isBlank()) {
                builder.reasoningEffort(params.reasoningEffort().trim());
            }
        }
        return builder.build();
    }
}