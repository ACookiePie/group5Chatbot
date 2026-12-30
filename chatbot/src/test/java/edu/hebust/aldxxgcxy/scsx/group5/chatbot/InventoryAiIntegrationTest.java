package edu.hebust.aldxxgcxy.scsx.group5.chatbot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.PendingAction;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.PendingActionService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.ToolCallLog;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.ToolCallLogMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.ToolRegistry;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.tool.InventoryQueryTool;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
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
class InventoryAiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private PendingActionService pendingActionService;
    @Autowired
    private ToolRegistry toolRegistry;
    @Autowired
    private ToolCallLogMapper toolCallLogMapper;
    @Autowired
    private InventoryQueryTool inventoryQueryTool;

    @Test
    void inventoryToolsProposeConfirmAndAudit() throws Exception {
        String token = login("admin", "admin123");
        MvcResult created = mockMvc.perform(post("/api/inventory")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "name", "测试工具药材", "spec", "饮片",
                                "quantity", 100, "safeStock", 50))))
                .andExpect(status().isCreated())
                .andReturn();
        long itemId = idOf(created);

        assertTrue(toolRegistry.hasTool("queryInventory"));
        assertTrue(toolRegistry.hasTool("proposeInventoryFlow"));
        ToolCallback queryCallback = Arrays.stream(toolRegistry.getToolCallbacks())
                .filter(cb -> "queryInventory".equals(cb.getToolDefinition().name()))
                .findFirst()
                .orElseThrow();
        ToolContext ctx = new ToolContext(Map.of(
                ToolRegistry.CTX_USER_ID, 1L,
                ToolRegistry.CTX_SESSION_ID, 1L,
                ToolRegistry.CTX_MESSAGE_ID, 9001L));
        String output = queryCallback.call(JsonUtil.toJson(Map.of(
                "name", "测试工具药材", "lowStockOnly", false)), ctx);
        assertTrue(output.contains("测试工具药材"), output);
        Long logCount = toolCallLogMapper.selectCount(new LambdaQueryWrapper<ToolCallLog>()
                .eq(ToolCallLog::getToolName, "queryInventory"));
        assertTrue(logCount != null && logCount > 0);

        Map<String, Object> proposal = parseMap(inventoryQueryTool.proposeInventoryFlow(
                null, "测试工具药材", "饮片", "OUT", new BigDecimal("20"), "工具提案", ctx));
        assertEquals("PROPOSED", proposal.get("status"));
        long actionId = ((Number) proposal.get("actionId")).longValue();
        PendingAction action = pendingActionService.get(actionId);
        assertEquals("INVENTORY_FLOW", action.getActionType());

        ToolContext noUserContext = new ToolContext(Map.of(
                ToolRegistry.CTX_SESSION_ID, 1L,
                ToolRegistry.CTX_MESSAGE_ID, 9002L));
        BizException missingUser = assertThrows(BizException.class,
                () -> inventoryQueryTool.proposeInventoryFlow(itemId, null, null, "IN",
                        BigDecimal.ONE, "", noUserContext));
        assertEquals(ErrorCode.BAD_REQUEST, missingUser.getErrorCode());
        assertTrue(missingUser.getMessage().contains(PendingActionService.MSG_MISSING_CONTEXT));

        BizException denied = assertThrows(BizException.class,
                () -> pendingActionService.confirm(actionId, 2L));
        assertEquals(ErrorCode.ACCESS_DENIED, denied.getErrorCode());

        PendingAction executed = pendingActionService.confirm(actionId, 1L);
        assertEquals("EXECUTED", executed.getStatus());
        Map<String, Object> result = parseMap(executed.getResultJson());
        assertEquals(0, new BigDecimal("80.00").compareTo(new BigDecimal(result.get("afterQty").toString())));

        BizException tooMuch = assertThrows(BizException.class,
                () -> inventoryQueryTool.proposeInventoryFlow(itemId, null, null, "OUT",
                        new BigDecimal("1000"), "", ctx));
        assertEquals(ErrorCode.STATE_ERROR, tooMuch.getErrorCode());

        mockMvc.perform(post("/api/inventory")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "name", "测试重名药材", "spec", "A", "quantity", 10, "safeStock", 2))))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/inventory")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "name", "测试重名药材", "spec", "B", "quantity", 10, "safeStock", 2))))
                .andExpect(status().isCreated());
        BizException ambiguous = assertThrows(BizException.class,
                () -> inventoryQueryTool.proposeInventoryFlow(null, "测试重名药材", null, "IN",
                        BigDecimal.ONE, "", ctx));
        assertEquals(ErrorCode.STATE_ERROR, ambiguous.getErrorCode());

        Map<String, Object> bySpec = parseMap(inventoryQueryTool.proposeInventoryFlow(
                null, "测试重名药材", "A", "IN", BigDecimal.ONE, "", ctx));
        long rejectActionId = ((Number) bySpec.get("actionId")).longValue();
        pendingActionService.reject(rejectActionId, 1L);
        assertEquals("REJECTED", pendingActionService.get(rejectActionId).getStatus());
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
        Map<String, Object> body = parseMap(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        return ((Number) castMap(body.get("data")).get("id")).longValue();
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
