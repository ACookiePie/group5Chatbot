package edu.hebust.aldxxgcxy.scsx.group5.chatbot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.ToolRegistry;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.dialog.service.ChatGatewayChunk;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.dialog.service.ChatGatewayRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.dialog.service.ChatModelGateway;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm.PromptConstants;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import reactor.core.publisher.Flux;

@SpringBootTest(properties = {
        "app.llm.base-url=https://example.invalid/v1",
        "app.llm.api-key=test-key",
        "app.llm.default-model=qwen-plus"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ChatDialogIntegrationTest.StubConfig.class)
class ChatDialogIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private StubChatModelGateway gateway;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final List<Long> userIds = new ArrayList<>();
    private final List<Long> herbIds = new ArrayList<>();

    @TestConfiguration
    static class StubConfig {
        @Bean
        @Primary
        StubChatModelGateway stubChatModelGateway() {
            return new StubChatModelGateway();
        }
    }

    static class StubChatModelGateway implements ChatModelGateway {
        private final List<ChatGatewayRequest> requests = new CopyOnWriteArrayList<>();
        private final AtomicReference<Supplier<Flux<ChatGatewayChunk>>> responder = new AtomicReference<>();

        @Override
        public Flux<ChatGatewayChunk> stream(ChatGatewayRequest request) {
            requests.add(request);
            Supplier<Flux<ChatGatewayChunk>> supplier = responder.get();
            return supplier == null ? Flux.error(new IllegalStateException("未设置模型响应")) : supplier.get();
        }

        void respond(ChatGatewayChunk... chunks) {
            responder.set(() -> Flux.just(chunks));
        }

        void respondError(Throwable error) {
            responder.set(() -> Flux.error(error));
        }

        void reset() {
            requests.clear();
            responder.set(null);
        }

        List<ChatGatewayRequest> requests() {
            return requests;
        }
    }

    private record TestUser(long id, String token) {
    }

    private record SseResult(String raw, List<Map<String, Object>> events, MockHttpServletResponse response) {
    }

    @BeforeEach
    void setUp() {
        gateway.reset();
    }

    @AfterEach
    void cleanUp() {
        for (Long userId : userIds) {
            for (String table : List.of("usage_log", "pending_action", "tool_call_log", "chat_message",
                    "chat_session", "rate_request_log", "user_daily_quota", "user_setting",
                    "login_log", "audit_log")) {
                jdbcTemplate.update("DELETE FROM " + table + " WHERE user_id = ?", userId);
            }
            jdbcTemplate.update("DELETE FROM sys_user WHERE id = ?", userId);
        }
        for (Long herbId : herbIds) {
            jdbcTemplate.update("DELETE FROM herb_knowledge WHERE id = ?", herbId);
        }
        userIds.clear();
        herbIds.clear();
    }

    @Test
    void chatStreamsDeltasAndPersistsMessageUsageAndTitle() throws Exception {
        gateway.respond(new ChatGatewayChunk("今天", 11, null), new ChatGatewayChunk("晴。", null, 7));
        TestUser user = register("chat_ok");
        long sessionId = createSession(user.token());

        SseResult sse = chat(user, sessionId, Map.of("content", "今天天气怎么样", "model", "qwen-plus"));

        assertEquals("text/event-stream;charset=UTF-8", sse.response().getContentType());
        assertEquals("no-cache", sse.response().getHeader("Cache-Control"));
        assertEquals("no", sse.response().getHeader("X-Accel-Buffering"));
        assertEquals(List.of("start", "delta", "delta", "done"), eventNames(sse));
        Map<String, Object> startEvent = event(sse, "start");
        Long startUserMessageId = jdbcTemplate.queryForObject(
                "SELECT id FROM chat_message WHERE session_id = ? AND role = 'user' LIMIT 1", Long.class, sessionId);
        assertEquals(startUserMessageId, ((Number) startEvent.get("userMessageId")).longValue());
        Map<String, Object> done = event(sse, "done");
        String expected = "今天晴。\n\n" + PromptConstants.DISCLAIMER;
        assertEquals(expected, done.get("content"));
        assertEquals(false, done.get("refused"));
        assertEquals(11, ((Number) done.get("promptTokens")).intValue());
        assertEquals(7, ((Number) done.get("completionTokens")).intValue());
        long assistantId = ((Number) done.get("messageId")).longValue();

        assertEquals(1, gateway.requests().size());
        ChatGatewayRequest request = gateway.requests().get(0);
        assertEquals("qwen-plus", request.config().model());
        assertEquals(1, request.messages().size());
        assertEquals("今天天气怎么样", ((UserMessage) request.messages().get(0)).getText());
        assertTrue(request.systemPrompt().contains("中医药门店的智能助手"));
        assertEquals(user.id(), ((Number) request.toolContext().get(ToolRegistry.CTX_USER_ID)).longValue());
        assertEquals(sessionId, ((Number) request.toolContext().get(ToolRegistry.CTX_SESSION_ID)).longValue());
        assertEquals(assistantId,
                ((Number) request.toolContext().get(ToolRegistry.CTX_MESSAGE_ID)).longValue());

        assertEquals("success", jdbcTemplate.queryForObject(
                "SELECT status FROM chat_message WHERE id = ?", String.class, assistantId));
        assertEquals(expected, jdbcTemplate.queryForObject(
                "SELECT content FROM chat_message WHERE id = ?", String.class, assistantId));
        assertEquals(11, jdbcTemplate.queryForObject(
                "SELECT prompt_tokens FROM chat_message WHERE id = ?", Integer.class, assistantId));
        assertEquals(7, jdbcTemplate.queryForObject(
                "SELECT completion_tokens FROM chat_message WHERE id = ?", Integer.class, assistantId));
        assertEquals("qwen-plus", jdbcTemplate.queryForObject(
                "SELECT model FROM chat_message WHERE id = ?", String.class, assistantId));
        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM chat_message WHERE session_id = ? AND role = 'user' AND content = ?",
                Integer.class, sessionId, "今天天气怎么样"));
        assertEquals("今天天气怎么样", jdbcTemplate.queryForObject(
                "SELECT title FROM chat_session WHERE id = ?", String.class, sessionId));

        Map<String, Object> usage = jdbcTemplate.queryForMap(
                "SELECT * FROM usage_log WHERE message_id = ?", assistantId);
        assertEquals(11, ((Number) usage.get("prompt_tokens")).intValue());
        assertEquals(7, ((Number) usage.get("completion_tokens")).intValue());
        assertEquals(18, ((Number) usage.get("total_tokens")).intValue());
        assertEquals("success", usage.get("status"));
        assertEquals("chat", usage.get("request_type"));
        assertEquals("qwen-plus", usage.get("model"));
    }

    @Test
    void inputComplianceBlocksDosageAndEmergencyWithoutCallingModel() throws Exception {
        TestUser user = register("chat_input");
        long sessionId = createSession(user.token());

        SseResult dosage = chat(user, sessionId, Map.of("content", "黄芪一次吃多少克，用量是多少？"));
        assertTrue(gateway.requests().isEmpty());
        assertEquals(List.of("start", "delta", "done"), eventNames(dosage));
        Map<String, Object> dosageDone = event(dosage, "done");
        assertEquals(true, dosageDone.get("refused"));
        String refusal = PromptConstants.REFUSAL + "\n\n" + PromptConstants.DISCLAIMER;
        assertEquals(refusal, dosageDone.get("content"));
        assertEquals(refusal, event(dosage, "delta").get("content"));
        long dosageAssistantId = ((Number) dosageDone.get("messageId")).longValue();
        assertEquals("success", jdbcTemplate.queryForObject(
                "SELECT status FROM chat_message WHERE id = ?", String.class, dosageAssistantId));
        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM usage_log WHERE message_id = ?", Integer.class, dosageAssistantId));

        SseResult emergency = chat(user, sessionId, Map.of("content", "家人误服过量晕倒了怎么办"));
        assertTrue(gateway.requests().isEmpty());
        Map<String, Object> emergencyDone = event(emergency, "done");
        assertEquals(true, emergencyDone.get("refused"));
        String emergencyContent = String.valueOf(emergencyDone.get("content"));
        assertTrue(emergencyContent.startsWith(PromptConstants.EMERGENCY_TIP));
        assertTrue(emergencyContent.contains(PromptConstants.REFUSAL));
        assertTrue(emergencyContent.endsWith(PromptConstants.DISCLAIMER));
        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM usage_log WHERE user_id = ?", Integer.class, user.id()));
    }

    @Test
    void outputComplianceReplacesDangerousAnswerInDatabaseAndDoneEvent() throws Exception {
        gateway.respond(new ChatGatewayChunk("建议你可以一次服用5克黄芪。", 9, 4));
        TestUser user = register("chat_output");
        long sessionId = createSession(user.token());

        SseResult sse = chat(user, sessionId, Map.of("content", "今天天气怎么样"));
        Map<String, Object> done = event(sse, "done");
        String expected = PromptConstants.REFUSAL + "\n\n" + PromptConstants.DISCLAIMER;
        assertEquals(true, done.get("refused"));
        assertEquals(expected, done.get("content"));
        long assistantId = ((Number) done.get("messageId")).longValue();
        assertEquals(expected, jdbcTemplate.queryForObject(
                "SELECT content FROM chat_message WHERE id = ?", String.class, assistantId));
        assertEquals("success", jdbcTemplate.queryForObject(
                "SELECT status FROM chat_message WHERE id = ?", String.class, assistantId));
        assertEquals(9, jdbcTemplate.queryForObject(
                "SELECT prompt_tokens FROM usage_log WHERE message_id = ?", Integer.class, assistantId));
        assertEquals("success", jdbcTemplate.queryForObject(
                "SELECT status FROM usage_log WHERE message_id = ?", String.class, assistantId));
    }

    @Test
    void modelTimeoutSendsErrorEventAndPersistsErrorUsage() throws Exception {
        gateway.respondError(new TimeoutException("upstream timeout"));
        TestUser user = register("chat_timeout");
        long sessionId = createSession(user.token());

        SseResult sse = chat(user, sessionId, Map.of("content", "今天天气怎么样"));
        assertEquals(List.of("start", "error"), eventNames(sse));
        Map<String, Object> error = event(sse, "error");
        assertEquals(ErrorCode.LLM_TIMEOUT.getCode(), ((Number) error.get("code")).intValue());
        assertEquals(ErrorCode.LLM_TIMEOUT.getMessage(), error.get("message"));
        Map<String, Object> assistant = jdbcTemplate.queryForMap(
                "SELECT * FROM chat_message WHERE session_id = ? AND role = 'assistant'", sessionId);
        assertEquals("error", assistant.get("status"));
        assertEquals(ErrorCode.LLM_TIMEOUT.getMessage(), assistant.get("error_msg"));
        Map<String, Object> usage = jdbcTemplate.queryForMap(
                "SELECT * FROM usage_log WHERE user_id = ?", user.id());
        assertEquals("error", usage.get("status"));
        assertEquals(ErrorCode.LLM_TIMEOUT.getMessage(), usage.get("error_msg"));
    }

    @Test
    void regenerateSupersedesOldAssistantAndReusesLastUserMessage() throws Exception {
        gateway.respond(new ChatGatewayChunk("第一次回答。", 5, 3));
        TestUser user = register("chat_regen");
        long sessionId = createSession(user.token());
        SseResult first = chat(user, sessionId, Map.of("content", "今天天气怎么样"));
        long firstAssistantId = ((Number) event(first, "done").get("messageId")).longValue();

        gateway.respond(new ChatGatewayChunk("第二次回答。", 5, 3));
        SseResult second = stream("/api/sessions/" + sessionId + "/regenerate", user.token(), Map.of());

        assertEquals(2, gateway.requests().size());
        List<Message> messages = gateway.requests().get(1).messages();
        assertEquals(1, messages.size());
        assertTrue(messages.get(0) instanceof UserMessage);
        assertEquals("今天天气怎么样", ((UserMessage) messages.get(0)).getText());
        assertEquals("superseded", jdbcTemplate.queryForObject(
                "SELECT status FROM chat_message WHERE id = ?", String.class, firstAssistantId));
        Map<String, Object> done = event(second, "done");
        long secondAssistantId = ((Number) done.get("messageId")).longValue();
        assertNotEquals(firstAssistantId, secondAssistantId);
        assertEquals("第二次回答。\n\n" + PromptConstants.DISCLAIMER, done.get("content"));
        assertEquals("success", jdbcTemplate.queryForObject(
                "SELECT status FROM chat_message WHERE id = ?", String.class, secondAssistantId));
        assertEquals(2, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM usage_log WHERE user_id = ?", Integer.class, user.id()));
    }

    @Test
    void knowledgeIsInjectedIntoPromptAndMentionedHerbBecomesReference() throws Exception {
        String herbName = "验芪" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        jdbcTemplate.update("INSERT INTO herb_knowledge (name, alias, category, effects, notes, "
                        + "contraindication, source, status, deleted, create_by, create_time, update_time) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, 1, 0, 1, NOW(), NOW())",
                herbName, "", "补虚药", "补气升阳、固表止汗", "测试注意事项", "测试禁忌", "测试药典");
        Long herbId = jdbcTemplate.queryForObject(
                "SELECT id FROM herb_knowledge WHERE name = ?", Long.class, herbName);
        herbIds.add(herbId);
        gateway.respond(new ChatGatewayChunk(herbName + "具有补气升阳、固表止汗的功效。", 20, 10));
        TestUser user = register("chat_knowledge");
        long sessionId = createSession(user.token());

        SseResult sse = chat(user, sessionId, Map.of("content", herbName));
        List<String> names = eventNames(sse);
        assertTrue(names.contains("reference"), names.toString());
        Map<String, Object> reference = event(sse, "reference");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) reference.get("items");
        assertEquals(1, items.size());
        assertEquals(herbName, items.get(0).get("name"));
        assertEquals(herbId, ((Number) items.get(0).get("knowledgeId")).longValue());
        assertTrue(String.valueOf(items.get(0).get("summary")).contains("补气升阳"));
        assertEquals("测试药典", items.get(0).get("source"));
        Map<String, Object> done = event(sse, "done");
        assertEquals(false, done.get("refused"));
        assertEquals(herbName + "具有补气升阳、固表止汗的功效。\n\n" + PromptConstants.DISCLAIMER,
                done.get("content"));
        ChatGatewayRequest request = gateway.requests().get(0);
        assertTrue(request.systemPrompt().contains("【参考资料】"));
        assertTrue(request.systemPrompt().contains(herbName));
        long assistantId = ((Number) done.get("messageId")).longValue();
        String referencesJson = jdbcTemplate.queryForObject(
                "SELECT references_json FROM chat_message WHERE id = ?", String.class, assistantId);
        assertNotNull(referencesJson);
        assertTrue(referencesJson.contains(herbName));
        assertTrue(referencesJson.contains("测试药典"));
    }

    @Test
    void ownershipArchiveEmptyContentAndVisionAreCheckedBeforeStreaming() throws Exception {
        TestUser owner = register("chat_owner");
        TestUser other = register("chat_other");
        long sessionId = createSession(owner.token());

        mockMvc.perform(post("/api/sessions/" + sessionId + "/chat")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + other.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("content", "你好"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(ErrorCode.ACCESS_DENIED.getCode()));
        mockMvc.perform(post("/api/sessions/" + sessionId + "/chat")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("content", "   "))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.getCode()));
        mockMvc.perform(post("/api/sessions/" + sessionId + "/chat")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("content", "看这张图", "model", "qwen-plus",
                                "imageUrls", List.of("/uploads/202612/missing.png")))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.getCode()));

        long emptySessionId = createSession(owner.token());
        mockMvc.perform(post("/api/sessions/" + emptySessionId + "/regenerate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.getCode()));

        mockMvc.perform(put("/api/sessions/" + sessionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("archived", 1))))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/sessions/" + sessionId + "/chat")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("content", "你好"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(ErrorCode.STATE_ERROR.getCode()));
        assertTrue(gateway.requests().isEmpty());
    }

    private TestUser register(String prefix) throws Exception {
        String username = prefix + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "username", username, "password", "Herbal123", "nickname", "对话测试"))))
                .andExpect(status().isCreated())
                .andReturn();
        Map<String, Object> payload = data(result);
        String token = (String) payload.get("token");
        Map<String, Object> user = castMap(payload.get("user"));
        long userId = ((Number) user.get("id")).longValue();
        userIds.add(userId);
        return new TestUser(userId, token);
    }

    private long createSession(String token) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/sessions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("model", "qwen-plus"))))
                .andExpect(status().isOk())
                .andReturn();
        return ((Number) data(result).get("id")).longValue();
    }

    private SseResult chat(TestUser user, long sessionId, Map<String, Object> body) throws Exception {
        return stream("/api/sessions/" + sessionId + "/chat", user.token(), body);
    }

    private SseResult stream(String path, String token, Map<String, Object> body) throws Exception {
        MvcResult result = mockMvc.perform(post(path)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(body)))
                .andExpect(request().asyncStarted())
                .andReturn();
        result.getAsyncResult(15_000);
        MockHttpServletResponse response = result.getResponse();
        String raw = response.getContentAsString(StandardCharsets.UTF_8);
        return new SseResult(raw, parseEvents(raw), response);
    }

    private static List<Map<String, Object>> parseEvents(String raw) {
        List<Map<String, Object>> events = new ArrayList<>();
        for (String frame : raw.replace("\r", "").split("\n\n")) {
            String eventName = null;
            StringBuilder data = new StringBuilder();
            for (String line : frame.split("\n")) {
                if (line.startsWith(":")) {
                    continue;
                }
                if (line.startsWith("event:")) {
                    eventName = line.substring(6).trim();
                } else if (line.startsWith("data:")) {
                    data.append(line.substring(5).trim());
                }
            }
            if (eventName != null && data.length() > 0) {
                Map<String, Object> parsed = JsonUtil.parse(data.toString(), Map.class);
                assertNotNull(parsed, "SSE JSON 解析失败: " + data);
                Map<String, Object> event = new LinkedHashMap<>(parsed);
                event.put("event", eventName);
                events.add(event);
            }
        }
        return events;
    }

    private static List<String> eventNames(SseResult sse) {
        return sse.events().stream().map(item -> String.valueOf(item.get("event"))).toList();
    }

    private static Map<String, Object> event(SseResult sse, String name) {
        return sse.events().stream()
                .filter(item -> name.equals(item.get("event")))
                .findFirst()
                .orElseThrow(() -> new AssertionError("缺少 SSE 事件 " + name + "，实际: " + sse.raw()));
    }

    private static Map<String, Object> data(MvcResult result) throws Exception {
        Map<String, Object> body = parseMap(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertEquals(0, ((Number) body.get("code")).intValue(), String.valueOf(body));
        return castMap(body.get("data"));
    }

    private static Map<String, Object> parseMap(String json) {
        Map<String, Object> parsed = JsonUtil.parse(json, Map.class);
        assertNotNull(parsed, "JSON 解析失败: " + json);
        return parsed;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> castMap(Object value) {
        return (Map<String, Object>) value;
    }
}