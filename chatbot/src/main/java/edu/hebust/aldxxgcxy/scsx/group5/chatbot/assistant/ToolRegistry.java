package edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant;

import jakarta.annotation.PostConstruct;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class ToolRegistry {

    public static final String CTX_USER_ID = "userId";
    public static final String CTX_SESSION_ID = "sessionId";
    public static final String CTX_MESSAGE_ID = "messageId";

    private final ApplicationContext applicationContext;
    private final ToolCallLogger toolCallLogger;

    private ToolCallback[] callbacks = new ToolCallback[0];

    @PostConstruct
    public void init() {
        Map<String, Object> tools = applicationContext.getBeansWithAnnotation(AiTool.class);
        Map<String, String> names = new HashMap<>();
        List<ToolCallback> wrapped = new ArrayList<>();
        for (Map.Entry<String, Object> entry : tools.entrySet()) {
            ToolCallback[] raw = MethodToolCallbackProvider.builder()
                    .toolObjects(entry.getValue())
                    .build()
                    .getToolCallbacks();
            for (ToolCallback callback : raw) {
                String name = callback.getToolDefinition().name();
                if (names.containsKey(name)) {
                    throw new IllegalStateException("工具名重复: " + name + " (" + names.get(name) + " 与 "
                            + entry.getKey() + ")");
                }
                names.put(name, entry.getKey());
                wrapped.add(new LoggingToolCallback(callback, toolCallLogger));
            }
        }
        this.callbacks = wrapped.toArray(new ToolCallback[0]);
        log.info("registered ai tools ({}): {}", callbacks.length, names.keySet());
    }

    public ToolCallback[] getToolCallbacks() {
        return callbacks;
    }

    public boolean hasTool(String name) {
        for (ToolCallback callback : callbacks) {
            if (callback.getToolDefinition().name().equals(name)) {
                return true;
            }
        }
        return false;
    }
}