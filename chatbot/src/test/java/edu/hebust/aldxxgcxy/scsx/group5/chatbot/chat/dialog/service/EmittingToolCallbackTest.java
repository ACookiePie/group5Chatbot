package edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.dialog.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.PendingAction;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.PendingActionService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.ToolRegistry;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;

class EmittingToolCallbackTest {

    record Event(String name, Object data) {
    }

    static class CollectingSink implements ChatEventSink {
        final List<Event> events = new ArrayList<>();
        boolean closed;

        @Override
        public void send(String event, Object data) {
            if (!closed) {
                events.add(new Event(event, data));
            }
        }

        @Override
        public void complete() {
            closed = true;
        }

        @Override
        public boolean isClosed() {
            return closed;
        }

        @Override
        public void setDisconnectListener(Runnable listener) {
        }
    }

    public static class ProposalTool {
        @Tool(name = "proposeTest", description = "测试提案工具")
        public String proposeTest(@ToolParam(description = "手机号") String phone) {
            return "{\"actionId\":123,\"status\":\"PROPOSED\"}";
        }
    }

    @Test
    void emitsStartDoneAndProposalWithMaskedArgs() {
        ToolCallback[] callbacks = MethodToolCallbackProvider.builder()
                .toolObjects(new ProposalTool())
                .build()
                .getToolCallbacks();
        LocalDateTime expiresAt = LocalDateTime.now().plusMinutes(5).withNano(0);
        PendingAction action = new PendingAction();
        action.setId(123L);
        action.setUserId(7L);
        action.setStatus("PROPOSED");
        action.setActionType("CREATE_APPOINTMENT");
        action.setTitle("新增预约");
        action.setPreviewJson("[{\"label\":\"会员\",\"value\":\"李明\"}]");
        action.setExpireAt(expiresAt);
        PendingActionService pendingActionService = new PendingActionService(null, null, null) {
            @Override
            public PendingAction get(Long id) {
                return Long.valueOf(123L).equals(id) ? action : null;
            }
        };
        CollectingSink sink = new CollectingSink();
        EmittingToolCallback callback = new EmittingToolCallback(callbacks[0], sink, pendingActionService);

        String result = callback.call("{\"phone\":\"13800138000\"}",
                new ToolContext(Map.of(ToolRegistry.CTX_USER_ID, 7L)));

        assertEquals("{\"actionId\":123,\"status\":\"PROPOSED\"}", result);
        assertEquals(3, sink.events.size());
        assertEquals("tool_call", sink.events.get(0).name());
        Map<?, ?> start = (Map<?, ?>) sink.events.get(0).data();
        assertEquals("start", start.get("status"));
        Map<?, ?> args = (Map<?, ?>) start.get("args");
        assertEquals("138****8000", args.get("phone"));
        assertEquals("tool_call", sink.events.get(1).name());
        Map<?, ?> done = (Map<?, ?>) sink.events.get(1).data();
        assertEquals("done", done.get("status"));
        assertEquals("已生成待确认提案", done.get("summary"));
        assertTrue(((Number) done.get("durationMs")).longValue() >= 0);
        assertEquals("action_proposal", sink.events.get(2).name());
        Map<?, ?> proposal = (Map<?, ?>) sink.events.get(2).data();
        assertEquals(123L, ((Number) proposal.get("actionId")).longValue());
        assertEquals("CREATE_APPOINTMENT", proposal.get("actionType"));
        assertEquals("新增预约", proposal.get("title"));
        assertEquals(expiresAt.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss")),
                proposal.get("expiresAt"));
        List<?> fields = (List<?>) proposal.get("fields");
        assertNotNull(fields);
        assertEquals(1, fields.size());
        assertEquals("会员", ((Map<?, ?>) fields.get(0)).get("label"));
    }

    @Test
    void doesNotEmitProposalEventWhenActionIsNotActive() {
        ToolCallback[] callbacks = MethodToolCallbackProvider.builder()
                .toolObjects(new ProposalTool())
                .build()
                .getToolCallbacks();

        for (String status : List.of("EXECUTED", "REJECTED", "FAILED", "EXPIRED", "CONFIRMED")) {
            PendingAction action = proposalAction(status, LocalDateTime.now().plusMinutes(5));
            assertEquals(2, callWithAction(callbacks[0], action).events.size(), "状态 " + status + " 不应发确认卡片");
        }
        PendingAction expired = proposalAction("PROPOSED", LocalDateTime.now().minusSeconds(1));
        assertEquals(2, callWithAction(callbacks[0], expired).events.size(), "已过期提案不应发确认卡片");
    }

    private static PendingAction proposalAction(String status, LocalDateTime expireAt) {
        PendingAction action = new PendingAction();
        action.setId(123L);
        action.setUserId(7L);
        action.setStatus(status);
        action.setActionType("CREATE_APPOINTMENT");
        action.setTitle("新增预约");
        action.setPreviewJson("[{\"label\":\"会员\",\"value\":\"李明\"}]");
        action.setExpireAt(expireAt);
        return action;
    }

    private static CollectingSink callWithAction(ToolCallback callback, PendingAction action) {
        PendingActionService pendingActionService = new PendingActionService(null, null, null) {
            @Override
            public PendingAction get(Long id) {
                return Long.valueOf(123L).equals(id) ? action : null;
            }
        };
        CollectingSink sink = new CollectingSink();
        new EmittingToolCallback(callback, sink, pendingActionService)
                .call("{\"phone\":\"13800138000\"}", new ToolContext(Map.of(ToolRegistry.CTX_USER_ID, 7L)));
        return sink;
    }
}