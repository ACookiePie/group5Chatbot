package edu.hebust.aldxxgcxy.scsx.group5.chatbot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.PendingActionService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.ToolRegistry;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto.AppointmentResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.service.AppointmentService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.tool.AppointmentQueryTool;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.support.TimeSupport;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.entity.MemberEntity;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.mapper.MemberMapper;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AssistantActionIntegrationTest {

    private static final AtomicInteger PHONE_SEQ = new AtomicInteger(7000);

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AppointmentQueryTool appointmentQueryTool;
    @Autowired
    private MemberMapper memberMapper;
    @Autowired
    private AppointmentService appointmentService;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private PendingActionService pendingActionService;

    private record TestUser(long id, String token) {
    }

    @Test
    void confirmAndRejectEndpointsEnforceOwnershipAndState() throws Exception {
        TestUser owner = register("asst_owner");
        TestUser other = register("asst_other");
        MemberEntity member = createMember();
        String future = TimeSupport.formatDateTime(LocalDateTime.now().plusDays(2).withNano(0));
        long actionId = propose(owner, member, future, "接口确认测试", 9101L);

        mockMvc.perform(post("/api/assistant/actions/" + actionId + "/confirm")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + other.token()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(ErrorCode.ACCESS_DENIED.getCode()));

        MvcResult confirmed = mockMvc.perform(post("/api/assistant/actions/" + actionId + "/confirm")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.actionId").value(actionId))
                .andExpect(jsonPath("$.data.status").value("EXECUTED"))
                .andExpect(jsonPath("$.data.resultJson").isString())
                .andReturn();
        String resultJson = String.valueOf(data(confirmed).get("resultJson"));
        Map<String, Object> result = parseMap(resultJson);
        long appointmentId = ((Number) result.get("appointmentId")).longValue();
        AppointmentResponse appointment = appointmentService.get(appointmentId);
        assertEquals("PENDING", appointment.getStatus());
        assertEquals("接口确认测试", appointment.getProject());
        assertEquals(member.getName(), appointment.getMemberName());
        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_log WHERE module = 'ASSISTANT' AND action = 'EXECUTE' "
                        + "AND method = 'execute'", Integer.class));
        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_log WHERE module = 'ASSISTANT' AND action = 'EXECUTE' "
                        + "AND method = 'confirm'", Integer.class));

        mockMvc.perform(post("/api/assistant/actions/" + actionId + "/confirm")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(ErrorCode.ACTION_PROCESSED.getCode()));

        long rejectId = propose(owner, member, future, "接口取消测试", 9102L);
        mockMvc.perform(post("/api/assistant/actions/" + rejectId + "/reject")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.actionId").value(rejectId))
                .andExpect(jsonPath("$.data.status").value("REJECTED"));
        mockMvc.perform(post("/api/assistant/actions/" + rejectId + "/confirm")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(ErrorCode.ACTION_PROCESSED.getCode()));

        mockMvc.perform(post("/api/assistant/actions/999999999/confirm")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ErrorCode.ACTION_NOT_FOUND.getCode()));

        long expiredId = propose(owner, member, future, "过期取消测试", 9103L);
        jdbcTemplate.update("UPDATE pending_action SET expire_at = DATE_SUB(NOW(), INTERVAL 1 MINUTE) WHERE id = ?",
                expiredId);
        mockMvc.perform(post("/api/assistant/actions/" + expiredId + "/reject")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ErrorCode.ACTION_NOT_FOUND.getCode()));
        assertEquals("EXPIRED", jdbcTemplate.queryForObject(
                "SELECT status FROM pending_action WHERE id = ?", String.class, expiredId));

        long expiredConfirmId = propose(owner, member, future, "过期确认测试", 9104L);
        jdbcTemplate.update("UPDATE pending_action SET expire_at = DATE_SUB(NOW(), INTERVAL 1 MINUTE) WHERE id = ?",
                expiredConfirmId);
        mockMvc.perform(post("/api/assistant/actions/" + expiredConfirmId + "/confirm")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ErrorCode.ACTION_NOT_FOUND.getCode()));
        assertEquals("EXPIRED", jdbcTemplate.queryForObject(
                "SELECT status FROM pending_action WHERE id = ?", String.class, expiredConfirmId));

        long staleConfirmedId = propose(owner, member, future, "遗留确认测试", 9105L);
        jdbcTemplate.update("UPDATE pending_action SET status = 'CONFIRMED', "
                + "update_time = DATE_SUB(NOW(), INTERVAL 15 MINUTE) WHERE id = ?", staleConfirmedId);
        pendingActionService.expireOverdue();
        Map<String, Object> staleRow = jdbcTemplate.queryForMap(
                "SELECT status, result_json FROM pending_action WHERE id = ?", staleConfirmedId);
        assertEquals("FAILED", staleRow.get("status"));
        assertTrue(String.valueOf(staleRow.get("result_json"))
                .contains(PendingActionService.MSG_CONFIRMED_TIMEOUT));
    }

    @Test
    void proposeLazilyExpiresStaleProposalAndConfirmRejectsIt() throws Exception {
        TestUser owner = register("asst_stale");
        MemberEntity member = createMember();
        String future = TimeSupport.formatDateTime(LocalDateTime.now().plusDays(2).withNano(0));
        long actionId = propose(owner, member, future, "过期提案复用测试", 9201L);
        jdbcTemplate.update("UPDATE pending_action SET expire_at = DATE_SUB(NOW(), INTERVAL 1 MINUTE) WHERE id = ?",
                actionId);

        Map<String, Object> context = Map.of(ToolRegistry.CTX_USER_ID, owner.id(),
                ToolRegistry.CTX_SESSION_ID, 1L, ToolRegistry.CTX_MESSAGE_ID, 9201L);
        String json = appointmentQueryTool.proposeCreateAppointment(member.getId(), null, "过期提案复用测试",
                future, "测试备注", new ToolContext(context));
        Map<String, Object> result = parseMap(json);
        assertEquals(actionId, ((Number) result.get("actionId")).longValue());
        assertEquals("EXPIRED", result.get("status"));
        assertEquals("EXPIRED", jdbcTemplate.queryForObject(
                "SELECT status FROM pending_action WHERE id = ?", String.class, actionId));
        mockMvc.perform(post("/api/assistant/actions/" + actionId + "/confirm")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ErrorCode.ACTION_NOT_FOUND.getCode()));
    }

    private long propose(TestUser user, MemberEntity member, String future, String project, long messageId) {
        Map<String, Object> context = Map.of(ToolRegistry.CTX_USER_ID, user.id(),
                ToolRegistry.CTX_SESSION_ID, 1L, ToolRegistry.CTX_MESSAGE_ID, messageId);
        String json = appointmentQueryTool.proposeCreateAppointment(member.getId(), null, project, future,
                "测试备注", new ToolContext(context));
        Map<String, Object> result = parseMap(json);
        assertEquals("PROPOSED", result.get("status"));
        return ((Number) result.get("actionId")).longValue();
    }

    private TestUser register(String prefix) throws Exception {
        String username = prefix + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "username", username, "password", "Herbal123", "nickname", "助手测试"))))
                .andExpect(status().isCreated())
                .andReturn();
        Map<String, Object> payload = data(result);
        Map<String, Object> user = castMap(payload.get("user"));
        return new TestUser(((Number) user.get("id")).longValue(), (String) payload.get("token"));
    }

    private MemberEntity createMember() {
        MemberEntity entity = new MemberEntity();
        entity.setName("助手测试会员" + PHONE_SEQ.incrementAndGet());
        entity.setPhone(String.valueOf(13722220000L + PHONE_SEQ.get()));
        entity.setGender("男");
        entity.setAge(30);
        entity.setLevel("普通");
        entity.setTags("");
        entity.setRemark("");
        entity.setCreateBy(1L);
        LocalDateTime now = LocalDateTime.now();
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        entity.setDeleted(0);
        memberMapper.insert(entity);
        return entity;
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
