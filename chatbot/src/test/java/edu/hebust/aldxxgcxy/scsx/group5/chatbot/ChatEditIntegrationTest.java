package edu.hebust.aldxxgcxy.scsx.group5.chatbot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.dialog.service.ChatGatewayChunk;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm.PromptConstants;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.upload.FileStorageService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.upload.UploadFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(properties = {
        "app.llm.base-url=https://example.invalid/v1",
        "app.llm.api-key=test-key",
        "app.llm.default-model=qwen-plus"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ChatEditIntegrationTest.StubConfig.class)
class ChatEditIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ChatDialogIntegrationTest.StubChatModelGateway gateway;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private FileStorageService fileStorageService;
    @Value("${app.upload.dir:./uploads}")
    private String uploadDir;

    private final List<Long> userIds = new ArrayList<>();

    @TestConfiguration
    static class StubConfig {
        @Bean
        @Primary
        ChatDialogIntegrationTest.StubChatModelGateway stubChatModelGateway() {
            return new ChatDialogIntegrationTest.StubChatModelGateway();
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
        userIds.clear();
    }

    @Test
    void editReplacesUserMessageSupersedesLaterMessagesAndStreamsNewReply() throws Exception {
        TestUser user = register("edit_main");
        long sessionId = createSession(user.token());
        gateway.respond(new ChatGatewayChunk("第一次回答。", 5, 3));
        chat(user, sessionId, Map.of("content", "今天天气怎么样", "model", "qwen-plus"));
        gateway.respond(new ChatGatewayChunk("第二次回答。", 5, 3));
        chat(user, sessionId, Map.of("content", "明天天气怎么样", "model", "qwen-plus"));
        Long firstUserId = jdbcTemplate.queryForObject(
                "SELECT id FROM chat_message WHERE session_id = ? AND role = 'user' ORDER BY id LIMIT 1",
                Long.class, sessionId);

        gateway.respond(new ChatGatewayChunk("编辑后的回答。", 6, 4));
        SseResult edited = stream("/api/sessions/" + sessionId + "/edit", user.token(),
                Map.of("messageId", firstUserId, "content", "昨天天气怎么样"));

        assertTrue(edited.response().getContentType().startsWith("text/event-stream"));
        assertEquals(firstUserId.longValue(),
                ((Number) event(edited, "start").get("userMessageId")).longValue());
        Map<String, Object> done = event(edited, "done");
        assertEquals("编辑后的回答。\n\n" + PromptConstants.DISCLAIMER, done.get("content"));

        assertEquals(3, gateway.requests().size());
        List<Message> messages = gateway.requests().get(2).messages();
        assertEquals(1, messages.size());
        assertTrue(messages.get(0) instanceof UserMessage);
        assertEquals("昨天天气怎么样", ((UserMessage) messages.get(0)).getText());
        assertEquals("昨天天气怎么样", jdbcTemplate.queryForObject(
                "SELECT content FROM chat_message WHERE id = ?", String.class, firstUserId));
        assertEquals("success", jdbcTemplate.queryForObject(
                "SELECT status FROM chat_message WHERE id = ?", String.class, firstUserId));
        assertEquals("qwen-plus", jdbcTemplate.queryForObject(
                "SELECT model FROM chat_message WHERE id = ?", String.class, firstUserId));

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, role, status FROM chat_message WHERE session_id = ? ORDER BY id", sessionId);
        assertEquals(5, rows.size());
        assertEquals("success", rows.get(0).get("status"));
        for (int i = 1; i <= 3; i++) {
            assertEquals("superseded", rows.get(i).get("status"), "message " + i);
        }
        long newAssistantId = ((Number) done.get("messageId")).longValue();
        assertEquals("assistant", rows.get(4).get("role"));
        assertEquals("success", rows.get(4).get("status"));
        assertEquals(newAssistantId, ((Number) rows.get(4).get("id")).longValue());
        assertEquals(3, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM usage_log WHERE user_id = ?", Integer.class, user.id()));

        Long supersededUserId = jdbcTemplate.queryForObject(
                "SELECT id FROM chat_message WHERE session_id = ? AND role = 'user' AND status = 'superseded' "
                        + "ORDER BY id LIMIT 1", Long.class, sessionId);
        mockMvc.perform(post("/api/sessions/" + sessionId + "/edit")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("messageId", supersededUserId, "content", "再编辑旧消息"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(ErrorCode.STATE_ERROR.getCode()));
        assertEquals(3, gateway.requests().size());
    }

    @Test
    void editImageUrlsOmittedKeepsImagesAndEmptyListClearsThem() throws Exception {
        TestUser user = register("edit_images");
        long sessionId = createSession(user.token());
        UploadFile upload = fileStorageService.storeImage(new MockMultipartFile(
                "file", "edit-test.png", "image/png", new byte[] {1, 2, 3, 4}), user.id());
        try {
            gateway.respond(new ChatGatewayChunk("带图回答。", 5, 3));
            chat(user, sessionId, Map.of("content", "看看图", "model", "qwen-vl-plus",
                    "imageUrls", List.of(upload.getUrl())));
            Long userId = jdbcTemplate.queryForObject(
                    "SELECT id FROM chat_message WHERE session_id = ? AND role = 'user' ORDER BY id LIMIT 1",
                    Long.class, sessionId);

            gateway.respond(new ChatGatewayChunk("保留图片回答。", 5, 3));
            stream("/api/sessions/" + sessionId + "/edit", user.token(),
                    Map.of("messageId", userId, "content", "只改文字", "model", "qwen-vl-plus"));
            assertTrue(jdbcTemplate.queryForObject(
                    "SELECT image_urls FROM chat_message WHERE id = ?", String.class, userId)
                    .contains(upload.getUrl()));
            UserMessage keepMessage = (UserMessage) gateway.requests().get(1).messages().get(0);
            assertTrue(!keepMessage.getMedia().isEmpty());

            gateway.respond(new ChatGatewayChunk("清空图片回答。", 5, 3));
            stream("/api/sessions/" + sessionId + "/edit", user.token(),
                    Map.of("messageId", userId, "content", "清空图片", "model", "qwen-vl-plus",
                            "imageUrls", List.of()));
            assertEquals(null, jdbcTemplate.queryForObject(
                    "SELECT image_urls FROM chat_message WHERE id = ?", String.class, userId));
            UserMessage clearedMessage = (UserMessage) gateway.requests().get(2).messages().get(0);
            assertTrue(clearedMessage.getMedia().isEmpty());
        } finally {
            jdbcTemplate.update("DELETE FROM upload_file WHERE id = ?", upload.getId());
            Path target = Paths.get(uploadDir).toAbsolutePath().normalize().resolve(upload.getStoredPath());
            Files.deleteIfExists(target);
        }
    }

    @Test
    void editValidatesOwnershipContentTargetTypeAndArchivedSession() throws Exception {
        TestUser owner = register("edit_owner");
        TestUser other = register("edit_other");
        long sessionId = createSession(owner.token());
        gateway.respond(new ChatGatewayChunk("回答。", 2, 2));
        chat(owner, sessionId, Map.of("content", "原始问题", "model", "qwen-plus"));
        Long userId = jdbcTemplate.queryForObject(
                "SELECT id FROM chat_message WHERE session_id = ? AND role = 'user' ORDER BY id LIMIT 1",
                Long.class, sessionId);
        Long assistantId = jdbcTemplate.queryForObject(
                "SELECT id FROM chat_message WHERE session_id = ? AND role = 'assistant' ORDER BY id LIMIT 1",
                Long.class, sessionId);

        mockMvc.perform(post("/api/sessions/" + sessionId + "/edit")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + other.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("messageId", userId, "content", "越权修改"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(ErrorCode.ACCESS_DENIED.getCode()));
        mockMvc.perform(post("/api/sessions/" + sessionId + "/edit")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("messageId", userId, "content", "   "))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.getCode()));
        mockMvc.perform(post("/api/sessions/" + sessionId + "/edit")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("content", "缺少消息 id"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.getCode()));
        mockMvc.perform(post("/api/sessions/" + sessionId + "/edit")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("messageId", assistantId, "content", "改助手消息"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.getCode()));
        mockMvc.perform(post("/api/sessions/" + sessionId + "/edit")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("messageId", 999999999L, "content", "不存在"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ErrorCode.NOT_FOUND.getCode()));
        assertEquals(1, gateway.requests().size());

        mockMvc.perform(put("/api/sessions/" + sessionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("archived", 1))))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/sessions/" + sessionId + "/edit")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("messageId", userId, "content", "归档后编辑"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(ErrorCode.STATE_ERROR.getCode()));
        assertEquals(1, gateway.requests().size());
    }

    private TestUser register(String prefix) throws Exception {
        String username = prefix + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "username", username, "password", "Herbal123", "nickname", "编辑测试"))))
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
