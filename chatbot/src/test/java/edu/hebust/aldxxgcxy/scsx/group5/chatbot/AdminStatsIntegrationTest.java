package edu.hebust.aldxxgcxy.scsx.group5.chatbot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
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
class AdminStatsIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void adminStatsOverviewAndTrend() throws Exception {
        String adminToken = login("admin", "admin123");
        Map<String, Object> beforeStats = data(mockMvc.perform(get("/api/admin/stats/overview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn());
        List<Map<String, Object>> beforePoints = castList(
                parseMap(mockMvc.perform(get("/api/admin/stats/trend").param("days", "3")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8)).get("data"));
        register("stats_user", "Password123", "统计用户");

        jdbcTemplate.update("INSERT INTO chat_session (user_id, title, model) VALUES (2, '统计会话', 'qwen-plus')");
        jdbcTemplate.update("INSERT INTO chat_message (session_id, user_id, role, content) VALUES (1, 2, 'user', 'hi')");
        jdbcTemplate.update("INSERT INTO usage_log (user_id, session_id, model, prompt_tokens, completion_tokens, "
                + "total_tokens, status, create_time) VALUES (2, 1, 'qwen-plus', 10, 20, 30, 'success', NOW())");
        jdbcTemplate.update("INSERT INTO usage_log (user_id, session_id, model, prompt_tokens, completion_tokens, "
                + "total_tokens, status, create_time) VALUES (2, 1, 'qwen-plus', 5, 5, 10, 'success', DATE_SUB(NOW(), INTERVAL 1 DAY))");
        jdbcTemplate.update("INSERT INTO usage_log (user_id, model, prompt_tokens, completion_tokens, "
                + "total_tokens, status, request_type, create_time) VALUES (2, 'demo-model', 50, 50, 100, 'success', 'demo', NOW())");
        jdbcTemplate.update("INSERT INTO inventory_item (name, spec, unit, quantity, safe_stock, location, status) "
                + "VALUES ('统计低库存', '饮片', 'g', 5, 10, '测试柜', 1)");

        MvcResult overview = mockMvc.perform(get("/api/admin/stats/overview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        Map<String, Object> stats = data(overview);
        assertEquals(((Number) beforeStats.get("userCount")).intValue() + 1,
                ((Number) stats.get("userCount")).intValue());
        assertEquals(((Number) beforeStats.get("sessionCount")).intValue() + 1,
                ((Number) stats.get("sessionCount")).intValue());
        assertEquals(((Number) beforeStats.get("messageCount")).intValue() + 1,
                ((Number) stats.get("messageCount")).intValue());
        assertEquals(((Number) beforeStats.get("totalTokens")).intValue() + 40,
                ((Number) stats.get("totalTokens")).intValue());
        assertEquals(((Number) beforeStats.get("memberCount")).intValue(),
                ((Number) stats.get("memberCount")).intValue());
        assertEquals(((Number) beforeStats.get("lowInventoryCount")).intValue() + 1,
                ((Number) stats.get("lowInventoryCount")).intValue());

        MvcResult trend = mockMvc.perform(get("/api/admin/stats/trend").param("days", "3")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        List<Map<String, Object>> points = castList(
                parseMap(trend.getResponse().getContentAsString(StandardCharsets.UTF_8)).get("data"));
        assertEquals(3, points.size());
        assertEquals(((Number) beforePoints.get(2).get("totalTokens")).intValue() + 30,
                ((Number) points.get(2).get("totalTokens")).intValue());
        assertEquals(((Number) beforePoints.get(2).get("requestCount")).intValue() + 1,
                ((Number) points.get(2).get("requestCount")).intValue());
        assertEquals(((Number) beforePoints.get(1).get("totalTokens")).intValue() + 10,
                ((Number) points.get(1).get("totalTokens")).intValue());

        mockMvc.perform(get("/api/admin/stats/trend").param("days", "31")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));

        String userToken = register("stats_plain", "Password123", "普通用户");
        mockMvc.perform(get("/api/admin/stats/overview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40300));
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
    private static List<Map<String, Object>> castList(Object value) {
        return (List<Map<String, Object>>) value;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> parseMap(String json) {
        return (Map<String, Object>) JsonUtil.parse(json, Map.class);
    }
}
