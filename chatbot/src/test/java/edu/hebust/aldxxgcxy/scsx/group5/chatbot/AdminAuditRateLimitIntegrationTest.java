package edu.hebust.aldxxgcxy.scsx.group5.chatbot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.aspect.AuditLogRecord;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.aspect.AuditLogRecordMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.ratelimit.RateLimitRule;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.ratelimit.RateLimitRuleMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.ratelimit.RateLimitService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminAuditRateLimitIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AuditLogRecordMapper auditLogRecordMapper;
    @Autowired
    private RateLimitRuleMapper rateLimitRuleMapper;
    @Autowired
    private RateLimitService rateLimitService;

    @Test
    void adminAuditLogQueryFiltersAndAccess() throws Exception {
        String adminToken = login("admin", "admin123");
        insertAudit("TEST_MOD", "CREATE", "admin", 1, LocalDateTime.now());
        insertAudit("TEST_MOD", "DELETE", "other", 0, LocalDateTime.now().minusDays(2));

        MvcResult result = mockMvc.perform(get("/api/admin/audit")
                        .param("module", "TEST_MOD")
                        .param("username", "admin")
                        .param("success", "1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andReturn();
        Map<String, Object> row = list(data(result)).get(0);
        assertEquals("CREATE", row.get("action"));
        assertTrue(row.containsKey("paramsMasked"));

        mockMvc.perform(get("/api/admin/audit").param("success", "9")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isBadRequest());

        String userToken = register("audit_user", "Password123", "审计普通用户");
        mockMvc.perform(get("/api/admin/audit")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40300));

        mockMvc.perform(put("/api/admin/users/2/status")
                        .with(request -> {
                            request.setRemoteAddr("192.168.1.50");
                            return request;
                        })
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .header("X-Forwarded-For", "203.0.113.9")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":1}"))
                .andExpect(status().isOk());
        AuditLogRecord audit = auditLogRecordMapper.selectOne(new LambdaQueryWrapper<AuditLogRecord>()
                .eq(AuditLogRecord::getModule, "ADMIN_USER")
                .eq(AuditLogRecord::getAction, "UPDATE_STATUS")
                .orderByDesc(AuditLogRecord::getId)
                .last("LIMIT 1"));
        assertEquals("192.168.1.50", audit.getIp());
    }

    @Test
    void adminRateLimitConfigUpdateAndEvictCache() throws Exception {
        String adminToken = login("admin", "admin123");
        insertRule("chat:perMinute", 20, 60, 1, "每分钟");
        insertRule("chat:perDay", 200, 86400, 1, "每日");

        mockMvc.perform(get("/api/admin/rate-limits")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2));

        assertEquals(20, rateLimitService.getRule("chat:perMinute").getLimitCount().intValue());
        mockMvc.perform(put("/api/admin/rate-limits/chat:perMinute")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"limitCount\":5,\"windowSeconds\":60,\"enabled\":1,\"description\":\"调整后\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.limitCount").value(5))
                .andExpect(jsonPath("$.data.description").value("调整后"));
        assertEquals(5, rateLimitService.getRule("chat:perMinute").getLimitCount().intValue());
        RateLimitRule direct = rateLimitRuleMapper.selectOne(new LambdaQueryWrapper<RateLimitRule>()
                .eq(RateLimitRule::getDimension, "chat:perMinute"));
        direct.setLimitCount(7);
        rateLimitRuleMapper.updateById(direct);
        assertEquals(7, rateLimitService.getRule("chat:perMinute").getLimitCount().intValue());

        mockMvc.perform(put("/api/admin/rate-limits/chat:perMinute")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"limitCount\":0,\"windowSeconds\":60,\"enabled\":1}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/admin/rate-limits/unknown:perMinute")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"limitCount\":5,\"windowSeconds\":60,\"enabled\":1}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/admin/rate-limits/chat:perDay")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"limitCount\":200,\"windowSeconds\":3600,\"enabled\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
        mockMvc.perform(put("/api/admin/rate-limits/chat:perDay")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"limitCount\":300,\"windowSeconds\":86400,\"enabled\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.windowSeconds").value(86400));
        mockMvc.perform(put("/api/admin/rate-limits/chat:perMinute")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"limitCount\":5,\"windowSeconds\":0,\"enabled\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));

        String userToken = register("rate_user", "Password123", "限流用户");
        mockMvc.perform(get("/api/admin/rate-limits")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40300));
    }

    private void insertAudit(String module, String action, String username, int success, LocalDateTime time) {
        AuditLogRecord record = new AuditLogRecord();
        record.setModule(module);
        record.setAction(action);
        record.setUsername(username);
        record.setUserId(1L);
        record.setMethod("test");
        record.setPath("/api/test");
        record.setParamsMasked("{\"password\":\"***\"}");
        record.setIp("127.0.0.1");
        record.setSuccess(success);
        record.setDurationMs(5L);
        record.setCreateTime(time);
        auditLogRecordMapper.insert(record);
    }

    private void insertRule(String dimension, int limit, int window, int enabled, String description) {
        RateLimitRule existing = rateLimitRuleMapper.selectOne(new LambdaQueryWrapper<RateLimitRule>()
                .eq(RateLimitRule::getDimension, dimension));
        if (existing == null) {
            RateLimitRule rule = new RateLimitRule();
            rule.setDimension(dimension);
            rule.setLimitCount(limit);
            rule.setWindowSeconds(window);
            rule.setEnabled(enabled);
            rule.setDescription(description);
            rule.setUpdateTime(LocalDateTime.now());
            rateLimitRuleMapper.insert(rule);
            return;
        }
        existing.setLimitCount(limit);
        existing.setWindowSeconds(window);
        existing.setEnabled(enabled);
        existing.setDescription(description);
        existing.setUpdateTime(LocalDateTime.now());
        rateLimitRuleMapper.updateById(existing);
    }

    private String register(String username, String password, String nickname) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "username", username, "password", password, "nickname", nickname))))
                .andExpect(status().isCreated())
                .andReturn();
        return String.valueOf(data(result).get("token"));
    }

    private String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("username", username, "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        return String.valueOf(data(result).get("token"));
    }

    private static Map<String, Object> data(MvcResult result) throws Exception {
        Map<String, Object> body = parseMap(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertEquals(0, ((Number) body.get("code")).intValue(), String.valueOf(body));
        return castMap(body.get("data"));
    }

    private static List<Map<String, Object>> list(Map<String, Object> page) {
        return castList(page.get("list"));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> castMap(Object value) {
        return (Map<String, Object>) value;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> castList(Object value) {
        return (List<Map<String, Object>>) value;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> parseMap(String json) {
        return (Map<String, Object>) JsonUtil.parse(json, Map.class);
    }
}
