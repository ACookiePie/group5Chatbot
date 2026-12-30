package edu.hebust.aldxxgcxy.scsx.group5.chatbot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.aspect.AuditLogRecord;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.aspect.AuditLogRecordMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import java.math.BigDecimal;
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
class InventoryCoreIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AuditLogRecordMapper auditLogRecordMapper;

    @Test
    void inventoryCrudFlowsAlertsAndValidation() throws Exception {
        String token = login("admin", "admin123");

        MvcResult created = mockMvc.perform(post("/api/inventory")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "name", "测试黄芪",
                                "spec", "饮片",
                                "unit", "g",
                                "quantity", 100,
                                "safeStock", 50,
                                "location", "测试柜"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.quantity").value(100.0))
                .andExpect(jsonPath("$.data.lowStock").value(false))
                .andReturn();
        long itemId = idOf(created);

        MvcResult initialFlows = mockMvc.perform(get("/api/inventory-flows").param("itemId", String.valueOf(itemId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        Map<String, Object> initialFlowPage = data(initialFlows);
        assertEquals(1, ((Number) initialFlowPage.get("total")).intValue());
        Map<String, Object> initialFlow = list(initialFlowPage).get(0);
        assertEquals("IN", initialFlow.get("flowType"));
        assertEquals("测试黄芪", initialFlow.get("itemName"));

        mockMvc.perform(post("/api/inventory")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "name", "测试黄芪", "spec", "饮片", "safeStock", 10))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(ErrorCode.CONFLICT.getCode()));

        mockMvc.perform(post("/api/inventory")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "name", "测试停用有量", "spec", "饮片",
                                "quantity", 10, "safeStock", 5, "status", 0))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.getCode()));
        mockMvc.perform(post("/api/inventory")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "name", "测试停用无初始", "spec", "饮片",
                                "safeStock", 5, "status", 0))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value(0));

        MvcResult lowCreated = mockMvc.perform(post("/api/inventory")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "name", "测试低库存药材", "spec", "颗粒", "quantity", 20, "safeStock", 30))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.lowStock").value(true))
                .andReturn();
        long lowId = idOf(lowCreated);
        MvcResult lowList = mockMvc.perform(get("/api/inventory").param("lowStockOnly", "true")
                        .param("keyword", "测试低库存").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        assertTrue(containsId(list(data(lowList)), lowId));

        postFlow(token, itemId, "OUT", new BigDecimal("30"), "领用");
        assertEquals(0, new BigDecimal("70.00").compareTo(itemQuantity(itemId, token)));
        postFlow(token, itemId, "IN", new BigDecimal("10"), "补货");
        assertEquals(0, new BigDecimal("80.00").compareTo(itemQuantity(itemId, token)));
        postFlow(token, itemId, "ADJUST", new BigDecimal("-5"), "盘点");
        assertEquals(0, new BigDecimal("75.00").compareTo(itemQuantity(itemId, token)));
        Long flowAuditCount = auditLogRecordMapper.selectCount(new LambdaQueryWrapper<AuditLogRecord>()
                .eq(AuditLogRecord::getModule, "INVENTORY")
                .eq(AuditLogRecord::getAction, "FLOW"));
        assertTrue(flowAuditCount != null && flowAuditCount > 0);

        MvcResult outFlows = mockMvc.perform(get("/api/inventory-flows")
                        .param("itemId", String.valueOf(itemId))
                        .param("flowType", "OUT")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(1, ((Number) data(outFlows).get("total")).intValue());

        mockMvc.perform(post("/api/inventory-flows")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "itemId", itemId, "flowType", "OUT", "quantity", 999))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(ErrorCode.STATE_ERROR.getCode()));
        mockMvc.perform(post("/api/inventory-flows")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "itemId", itemId, "flowType", "ADJUST", "quantity", -1000))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(ErrorCode.STATE_ERROR.getCode()));
        mockMvc.perform(post("/api/inventory-flows")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "itemId", itemId, "flowType", "BAD", "quantity", 1))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.getCode()));
        mockMvc.perform(post("/api/inventory-flows")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "itemId", itemId, "flowType", "ADJUST", "quantity", 0))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/inventory/" + itemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "name", "测试黄芪", "spec", "饮片", "unit", "g",
                                "safeStock", 80, "location", "测试柜B", "status", 1))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.quantity").value(75.0))
                .andExpect(jsonPath("$.data.lowStock").value(true))
                .andExpect(jsonPath("$.data.location").value("测试柜B"));

        mockMvc.perform(delete("/api/inventory/" + itemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/inventory/" + itemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ErrorCode.NOT_FOUND.getCode()));
        mockMvc.perform(post("/api/inventory")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "name", "测试黄芪", "spec", "饮片", "safeStock", 10))))
                .andExpect(status().isConflict());
        assertFalse(itemId <= 0);
    }

    private void postFlow(String token, long itemId, String type, BigDecimal quantity, String remark) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("itemId", itemId);
        body.put("flowType", type);
        body.put("quantity", quantity);
        body.put("remark", remark);
        mockMvc.perform(post("/api/inventory-flows")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(body)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(0));
    }

    private BigDecimal itemQuantity(long itemId, String token) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/inventory/" + itemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        return new BigDecimal(String.valueOf(data(result).get("quantity")));
    }

    private String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("username", username, "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        Map<String, Object> login = parseMap(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        Map<String, Object> body = castMap(login.get("data"));
        return String.valueOf(body.get("token"));
    }

    private static long idOf(MvcResult result) throws Exception {
        return ((Number) data(result).get("id")).longValue();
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
    private static List<Map<String, Object>> list(Map<String, Object> page) {
        return (List<Map<String, Object>>) page.get("list");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> parseMap(String json) {
        return (Map<String, Object>) JsonUtil.parse(json, Map.class);
    }

    private static boolean containsId(List<Map<String, Object>> rows, long id) {
        return rows.stream().anyMatch(row -> ((Number) row.get("id")).longValue() == id);
    }
}
