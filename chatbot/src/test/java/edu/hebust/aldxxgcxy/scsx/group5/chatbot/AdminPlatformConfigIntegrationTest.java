package edu.hebust.aldxxgcxy.scsx.group5.chatbot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.aspect.AuditLogRecord;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.aspect.AuditLogRecordMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.platform.PlatformConfigService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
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
class AdminPlatformConfigIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private PlatformConfigService platformConfigService;
    @Autowired
    private AuditLogRecordMapper auditLogRecordMapper;

    @Test
    void adminPlatformConfigMaskRegisterSwitchAndValidation() throws Exception {
        String adminToken = login("admin", "Admin@12345");

        mockMvc.perform(get("/api/admin/config")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.registerEnabled").value(true))
                .andExpect(jsonPath("$.data.platformApiKeyConfigured").value(false));

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("defaultModel", "qwen-plus");
        payload.put("models", List.of(
                Map.of("name", "qwen-plus", "label", "通义千问 Plus", "vision", false, "tools", true),
                Map.of("name", "qwen-vl-plus", "label", "通义千问 VL", "vision", true, "tools", true)));
        payload.put("registerEnabled", false);
        payload.put("platformBaseUrl", "https://llm.example.com/v1");
        payload.put("apiKey", "sk-secret-abcd1234");
        mockMvc.perform(put("/api/admin/config")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(payload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.defaultModel").value("qwen-plus"))
                .andExpect(jsonPath("$.data.models.length()").value(2))
                .andExpect(jsonPath("$.data.registerEnabled").value(false))
                .andExpect(jsonPath("$.data.platformApiKeyConfigured").value(true))
                .andExpect(jsonPath("$.data.platformApiKeyMasked").value("****1234"));
        String encryptedKey = platformConfigService.get("platform_api_key_enc");
        assertNotNull(encryptedKey);
        assertFalse(encryptedKey.contains("sk-secret-abcd1234"));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"closed_reg","password":"Password123","nickname":"关闭注册"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40300));

        mockMvc.perform(put("/api/admin/config")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"registerEnabled\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.platformApiKeyConfigured").value(true))
                .andExpect(jsonPath("$.data.platformApiKeyMasked").value("****1234"))
                .andExpect(jsonPath("$.data.registerEnabled").value(true));
        register("reopen_reg", "Password123", "重开注册");

        List<AuditLogRecord> audits = auditLogRecordMapper.selectList(new LambdaQueryWrapper<AuditLogRecord>()
                .eq(AuditLogRecord::getModule, "PLATFORM_CONFIG"));
        assertFalse(audits.isEmpty());
        assertTrue(audits.stream().noneMatch(a -> a.getParamsMasked() != null
                && a.getParamsMasked().contains("sk-secret-abcd1234")));

        mockMvc.perform(put("/api/admin/config")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"defaultModel\":\"not-exist\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/admin/config")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"models":[{"name":"m1","label":"M1"},{"name":"m1","label":"M2"}]}
                                """))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/admin/config")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"platformBaseUrl\":\"ftp://bad\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/admin/config")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clearPlatformApiKey\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.platformApiKeyConfigured").value(false))
                .andExpect(jsonPath("$.data.platformApiKeyMasked").value(""));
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

    @SuppressWarnings("unchecked")
    private static Map<String, Object> castMap(Object value) {
        return (Map<String, Object>) value;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> parseMap(String json) {
        return (Map<String, Object>) JsonUtil.parse(json, Map.class);
    }
}
