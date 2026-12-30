package edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.dialog.service;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.PendingAction;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.PendingActionService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.ToolRegistry;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.crypto.MaskUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.metadata.ToolMetadata;
import tools.jackson.core.type.TypeReference;

/** 在共享工具回调外再包一层：向当前 SSE 发送 tool_call / action_proposal 事件。 */
public class EmittingToolCallback implements ToolCallback {

    private final ToolCallback delegate;
    private final ChatEventSink sink;
    private final PendingActionService pendingActionService;

    public EmittingToolCallback(ToolCallback delegate, ChatEventSink sink,
                                PendingActionService pendingActionService) {
        this.delegate = delegate;
        this.sink = sink;
        this.pendingActionService = pendingActionService;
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
        String name = delegate.getToolDefinition().name();
        long start = System.currentTimeMillis();
        if (!sink.isClosed()) {
            Map<String, Object> event = new LinkedHashMap<>();
            event.put("name", name);
            event.put("status", "start");
            Map<String, Object> args = parseMap(MaskUtil.maskJson(toolInput));
            if (args != null) {
                event.put("args", args);
            }
            sink.send("tool_call", event);
        }
        String result;
        try {
            result = toolContext == null ? delegate.call(toolInput) : delegate.call(toolInput, toolContext);
        } catch (RuntimeException e) {
            result = "工具执行失败: " + e.getMessage() + "。请如实告知用户查询失败，不要编造数据。";
        }
        long duration = System.currentTimeMillis() - start;
        if (result != null && !sink.isClosed()) {
            Map<String, Object> done = new LinkedHashMap<>();
            done.put("name", name);
            done.put("status", "done");
            done.put("durationMs", duration);
            done.put("summary", summarize(result));
            sink.send("tool_call", done);
            emitProposal(result, toolContext);
        }
        return result;
    }

    private void emitProposal(String result, ToolContext toolContext) {
        Map<String, Object> parsed = parseMap(result);
        if (parsed == null || sink.isClosed()) {
            return;
        }
        Long actionId = asLong(parsed.get("actionId"));
        if (actionId == null) {
            return;
        }
        PendingAction action = pendingActionService.get(actionId);
        if (action == null) {
            return;
        }
        // propose 幂等复用旧提案时会返回已处理/已过期状态，只有仍处于 PROPOSED 且未过期的提案才应推送确认卡片。
        if (!"PROPOSED".equals(action.getStatus())) {
            return;
        }
        if (action.getExpireAt() != null && action.getExpireAt().isBefore(LocalDateTime.now())) {
            return;
        }
        Long contextUserId = toolContext == null ? null : asLong(toolContext.getContext().get(ToolRegistry.CTX_USER_ID));
        if (contextUserId != null && action.getUserId() != null && !contextUserId.equals(action.getUserId())) {
            return;
        }
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("actionId", action.getId());
        event.put("actionType", action.getActionType());
        event.put("title", action.getTitle());
        event.put("fields", parseFields(action.getPreviewJson()));
        event.put("expiresAt", action.getExpireAt() == null
                ? null : action.getExpireAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss")));
        sink.send("action_proposal", event);
    }

    private static String summarize(String result) {
        if (result == null || result.isBlank()) {
            return "工具返回空结果";
        }
        Map<String, Object> map = parseMap(result);
        if (map != null) {
            Object rows = map.get("rows");
            if (rows instanceof Number number) {
                return "命中 " + number.intValue() + " 条";
            }
            if (map.get("actionId") != null) {
                return "已生成待确认提案";
            }
            Object message = map.get("message");
            if (message instanceof String text) {
                return truncate(text, 80);
            }
        }
        return truncate(MaskUtil.maskJson(result), 80);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> parseMap(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        Object parsed = JsonUtil.parse(json, Map.class);
        return parsed instanceof Map ? (Map<String, Object>) parsed : null;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> parseFields(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        List<Map<String, Object>> fields = JsonUtil.parseList(json,
                new TypeReference<List<Map<String, Object>>>() {
                });
        return fields == null ? List.of() : fields;
    }

    private static Long asLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            try {
                return Long.parseLong(text.trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return "";
        }
        return value.length() > max ? value.substring(0, max) : value;
    }
}
