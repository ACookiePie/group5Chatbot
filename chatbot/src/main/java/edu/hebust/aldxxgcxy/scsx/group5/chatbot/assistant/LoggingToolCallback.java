package edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.crypto.MaskUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.metadata.ToolMetadata;

public class LoggingToolCallback implements ToolCallback {

    private final ToolCallback delegate;
    private final ToolCallLogger logger;

    public LoggingToolCallback(ToolCallback delegate, ToolCallLogger logger) {
        this.delegate = delegate;
        this.logger = logger;
    }

    @Override
    public ToolDefinition getToolDefinition() {
        return delegate.getToolDefinition();
    }

    @Override
    public ToolMetadata getToolMetadata() {
        return delegate.getToolMetadata();
    }

    @Override
    public String call(String toolInput) {
        return call(toolInput, null);
    }

    @Override
    public String call(String toolInput, ToolContext toolContext) {
        long start = System.currentTimeMillis();
        String toolName = delegate.getToolDefinition().name();
        Long userId = getLong(toolContext, ToolRegistry.CTX_USER_ID);
        Long sessionId = getLong(toolContext, ToolRegistry.CTX_SESSION_ID);
        Long messageId = getLong(toolContext, ToolRegistry.CTX_MESSAGE_ID);
        try {
            String result = toolContext == null ? delegate.call(toolInput) : delegate.call(toolInput, toolContext);
            logger.record(userId, sessionId, messageId, toolName, toolInput, result, true, null,
                    System.currentTimeMillis() - start);
            return result;
        } catch (RuntimeException e) {
            String error = sanitize(e);
            logger.record(userId, sessionId, messageId, toolName, toolInput, null, false, error,
                    System.currentTimeMillis() - start);
            if (e instanceof BizException) {
                return "工具执行失败: " + error + "。请如实告知用户查询失败，不要编造数据。";
            }
            return "工具执行失败，请稍后重试。请如实告知用户查询失败，不要编造数据。";
        }
    }

    private static String sanitize(Throwable e) {
        String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        String masked = MaskUtil.maskJson(message);
        return masked.length() > 300 ? masked.substring(0, 300) : masked;
    }

    private Long getLong(ToolContext context, String key) {
        if (context == null || context.getContext() == null) {
            return null;
        }
        Object value = context.getContext().get(key);
        if (value instanceof Number number) {
            return number.longValue();
        }
        return null;
    }
}