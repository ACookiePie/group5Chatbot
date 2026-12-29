package edu.hebust.aldxxgcxy.scsx.group5.chatbot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.PendingAction;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.PendingActionService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.ToolCallLog;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.ToolCallLogMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.ToolRegistry;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto.AppointmentResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto.ServiceOrderResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.service.AppointmentService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.service.ServiceOrderService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.support.TimeSupport;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.tool.AppointmentQueryTool;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.tool.ServiceOrderTool;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.entity.ChatMessage;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.service.ChatMessageService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.service.ChatSessionService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.support.TestTokenConfig;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestTokenConfig.class)
@Transactional
class SessionAppointmentIntegrationTest {

    private static final String TOKEN_USER2 = "test-2-user";
    private static final String TOKEN_USER3 = "test-3-user";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ChatSessionService sessionService;
    @Autowired
    private ChatMessageService messageService;
    @Autowired
    private AppointmentService appointmentService;
    @Autowired
    private ServiceOrderService serviceOrderService;
    @Autowired
    private PendingActionService pendingActionService;
    @Autowired
    private AppointmentQueryTool appointmentQueryTool;
    @Autowired
    private ServiceOrderTool serviceOrderTool;
    @Autowired
    private ToolRegistry toolRegistry;
    @Autowired
    private ToolCallLogMapper toolCallLogMapper;

    @Test
    void sessionCrudOwnershipAndHistory() throws Exception {
        MvcResult created = mockMvc.perform(post("/api/sessions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("title", "测试会话A", "model", "qwen-plus"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.title").value("测试会话A"))
                .andReturn();
        long sid = ((Number) data(created).get("id")).longValue();

        // 标题搜索
        MvcResult searched = mockMvc.perform(get("/api/sessions").param("keyword", "测试会话A")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(1, ((Number) data(searched).get("total")).intValue());

        // 重命名（PUT 全量与 /rename）
        mockMvc.perform(put("/api/sessions/" + sid)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("title", "改名后的会话"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("改名后的会话"));
        mockMvc.perform(put("/api/sessions/" + sid + "/rename")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("title", "新名字"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("新名字"));

        // 置顶排最前
        mockMvc.perform(put("/api/sessions/" + sid)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("pinned", 1))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pinned").value(1));
        MvcResult listed = mockMvc.perform(get("/api/sessions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2))
                .andExpect(status().isOk())
                .andReturn();
        List<Map<String, Object>> sessions = listData(listed);
        assertFalse(sessions.isEmpty());
        assertEquals(sid, ((Number) sessions.get(0).get("id")).longValue());

        // 归属校验：他人访问返回 403 / 40301
        mockMvc.perform(get("/api/sessions/" + sid)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER3))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
        mockMvc.perform(put("/api/sessions/" + sid)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER3)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("title", "越权改名"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
        mockMvc.perform(delete("/api/sessions/" + sid)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER3))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
        mockMvc.perform(get("/api/sessions/" + sid + "/messages")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER3))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));

        // 消息历史：写入两条，按 id 倒序分页
        ChatMessage userMsg = messageService.appendUserMessage(sid, 2L, "你好，黄芪有什么功效", "qwen-plus", List.of());
        ChatMessage assistantMsg = messageService.appendAssistantMessage(sid, 2L, "qwen-plus");
        messageService.updateAssistantMessage(assistantMsg.getId(), "黄芪补气升阳", "success", null, 12, 34,
                List.of(Map.of("knowledgeId", 1, "name", "黄芪", "summary", "补气升阳", "source", "《中国药典》")));

        MvcResult msgPage1 = mockMvc.perform(get("/api/sessions/" + sid + "/messages")
                        .param("page", "1").param("size", "1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2))
                .andExpect(status().isOk())
                .andReturn();
        Map<String, Object> msgData = data(msgPage1);
        assertEquals(2, ((Number) msgData.get("total")).intValue());
        List<Map<String, Object>> firstPage = castList(msgData.get("list"));
        assertEquals(1, firstPage.size());
        assertEquals(assistantMsg.getId(), ((Number) firstPage.get(0).get("id")).longValue());
        assertEquals("success", firstPage.get(0).get("status"));
        assertEquals(34, ((Number) firstPage.get(0).get("completionTokens")).intValue());

        MvcResult msgPage2 = mockMvc.perform(get("/api/sessions/" + sid + "/messages")
                        .param("page", "2").param("size", "1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2))
                .andExpect(status().isOk())
                .andReturn();
        List<Map<String, Object>> secondPage = castList(data(msgPage2).get("list"));
        assertEquals(userMsg.getId(), ((Number) secondPage.get(0).get("id")).longValue());
        assertEquals("user", secondPage.get(0).get("role"));

        // 默认标题在首条消息后自动摘要
        MvcResult autoCreated = mockMvc.perform(post("/api/sessions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andReturn();
        long autoSid = ((Number) data(autoCreated).get("id")).longValue();
        assertEquals("新对话", data(autoCreated).get("title"));
        messageService.appendUserMessage(autoSid, 2L, "请介绍一下黄芪的功效与日常养生建议", "qwen-plus", null);
        String autoTitle = sessionService.get(autoSid, 2L).getTitle();
        assertNotEquals("新对话", autoTitle);
        assertTrue(autoTitle.length() <= 20);

        // 归档后默认列表不显示，归档列表可见
        mockMvc.perform(put("/api/sessions/" + sid)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("archived", 1))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.archived").value(1));
        MvcResult defaultList = mockMvc.perform(get("/api/sessions").param("keyword", "新名字")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(0, ((Number) data(defaultList).get("total")).intValue());
        MvcResult archivedList = mockMvc.perform(get("/api/sessions").param("keyword", "新名字").param("archived", "1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(1, ((Number) data(archivedList).get("total")).intValue());

        // 逻辑删除：列表与详情不可见，消息接口返回不存在
        mockMvc.perform(delete("/api/sessions/" + sid)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        mockMvc.perform(get("/api/sessions/" + sid)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40400));
        mockMvc.perform(get("/api/sessions/" + sid + "/messages")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40400));
        MvcResult afterDelete = mockMvc.perform(get("/api/sessions").param("keyword", "新名字")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(0, ((Number) data(afterDelete).get("total")).intValue());
    }

    @Test
    void appointmentCrudStatusAndValidation() throws Exception {
        String future = TimeSupport.formatDateTime(LocalDateTime.now().plusDays(2).withNano(0));
        String past = TimeSupport.formatDateTime(LocalDateTime.now().minusHours(1).withNano(0));

        MvcResult created = mockMvc.perform(post("/api/appointments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "memberId", 1, "project", "集成测试艾灸", "appointTime", future, "remark", "测试备注"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.memberName").value("张伟"))
                .andReturn();
        long id = ((Number) data(created).get("id")).longValue();

        // 预约时间不能早于当前时间
        mockMvc.perform(post("/api/appointments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "memberId", 1, "project", "过去时间", "appointTime", past))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
        // 会员必须存在
        mockMvc.perform(post("/api/appointments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "memberId", 999999, "project", "无会员", "appointTime", future))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40400));

        // 状态流转：PENDING -> CONFIRMED -> DONE
        mockMvc.perform(put("/api/appointments/" + id + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("status", "CONFIRMED"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"));
        mockMvc.perform(put("/api/appointments/" + id + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("status", "DONE"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DONE"));
        // 已完成不能回退
        mockMvc.perform(put("/api/appointments/" + id + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("status", "PENDING"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));
        // 已完成不可修改、不可删除
        mockMvc.perform(put("/api/appointments/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "memberId", 1, "project", "改项目", "appointTime", future))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));
        mockMvc.perform(delete("/api/appointments/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));

        // 列表筛选：日期范围 + 状态 + 会员
        MvcResult listed = mockMvc.perform(get("/api/appointments")
                        .param("dateStart", LocalDate.now().toString())
                        .param("dateEnd", LocalDate.now().plusDays(5).toString())
                        .param("status", "DONE")
                        .param("memberId", "1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2))
                .andExpect(status().isOk())
                .andReturn();
        assertTrue(containsId(listData(listed), id));

        // 待确认可取消并可删除
        MvcResult created2 = mockMvc.perform(post("/api/appointments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "memberId", 2, "project", "集成测试推拿", "appointTime", future))))
                .andExpect(status().isOk())
                .andReturn();
        long id2 = ((Number) data(created2).get("id")).longValue();
        mockMvc.perform(put("/api/appointments/" + id2 + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("status", "CANCELLED"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));
        mockMvc.perform(put("/api/appointments/" + id2 + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("status", "CONFIRMED"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));
        mockMvc.perform(delete("/api/appointments/" + id2)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/appointments/" + id2)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40400));
    }

    @Test
    void serviceOrderCrudStatus() throws Exception {
        String now = TimeSupport.formatDateTime(LocalDateTime.now().withNano(0));

        MvcResult created = mockMvc.perform(post("/api/service-orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "memberId", 1, "project", "集成测试服务", "serverName", "王药师",
                                "startTime", now, "materialNote", "测试耗材"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.data.memberName").value("张伟"))
                .andReturn();
        long id = ((Number) data(created).get("id")).longValue();

        // 字段校验
        Map<String, Object> missingServer = new LinkedHashMap<>();
        missingServer.put("memberId", 1);
        missingServer.put("project", "缺服务人");
        missingServer.put("startTime", now);
        mockMvc.perform(post("/api/service-orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(missingServer)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
        // 会员必须存在
        mockMvc.perform(post("/api/service-orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "memberId", 999999, "project", "无会员", "serverName", "王药师", "startTime", now))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40400));

        // 进行中可改
        mockMvc.perform(put("/api/service-orders/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "memberId", 1, "project", "集成测试服务", "serverName", "李药师",
                                "startTime", now, "materialNote", "改后耗材"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.serverName").value("李药师"))
                .andExpect(jsonPath("$.data.materialNote").value("改后耗材"));

        // 进行中不可删
        mockMvc.perform(delete("/api/service-orders/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));

        // IN_PROGRESS -> DONE，终态不可再流转、不可改
        mockMvc.perform(put("/api/service-orders/" + id + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("status", "DONE"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DONE"));
        mockMvc.perform(put("/api/service-orders/" + id + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("status", "CANCELLED"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));
        mockMvc.perform(put("/api/service-orders/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "memberId", 1, "project", "改项目", "serverName", "王药师", "startTime", now))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));

        // 已完成可删
        mockMvc.perform(delete("/api/service-orders/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2))
                .andExpect(status().isOk());

        // 进行中可取消，列表按会员姓名与状态查到
        MvcResult created2 = mockMvc.perform(post("/api/service-orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "memberId", 1, "project", "集成测试服务2", "serverName", "王药师", "startTime", now))))
                .andExpect(status().isOk())
                .andReturn();
        long id2 = ((Number) data(created2).get("id")).longValue();
        mockMvc.perform(put("/api/service-orders/" + id2 + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("status", "CANCELLED"))))
                .andExpect(status().isOk());
        MvcResult listed = mockMvc.perform(get("/api/service-orders")
                        .param("memberName", "张伟")
                        .param("status", "CANCELLED")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2))
                .andExpect(status().isOk())
                .andReturn();
        assertTrue(containsId(listData(listed), id2));
        mockMvc.perform(delete("/api/service-orders/" + id2)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_USER2))
                .andExpect(status().isOk());
    }

    @Test
    void aiToolsProposeConfirmAndLog() throws Exception {
        assertTrue(toolRegistry.hasTool("queryAppointment"));
        assertTrue(toolRegistry.hasTool("proposeCreateAppointment"));
        assertTrue(toolRegistry.hasTool("proposeUpdateAppointmentStatus"));
        assertTrue(toolRegistry.hasTool("proposeCreateServiceOrder"));

        // 经注册表调用，验证 @Tool 注册与 tool_call_log 落库
        ToolCallback queryCallback = Arrays.stream(toolRegistry.getToolCallbacks())
                .filter(cb -> "queryAppointment".equals(cb.getToolDefinition().name()))
                .findFirst()
                .orElseThrow();
        String queryInput = JsonUtil.toJson(Map.of(
                "dateStart", "", "dateEnd", "", "status", "PENDING", "memberName", "张伟"));
        String queryOutput = queryCallback.call(queryInput,
                new ToolContext(Map.of(ToolRegistry.CTX_USER_ID, 2L, ToolRegistry.CTX_SESSION_ID, 1L,
                        ToolRegistry.CTX_MESSAGE_ID, 9001L)));
        assertTrue(queryOutput.contains("张伟"), queryOutput);
        Long logCount = toolCallLogMapper.selectCount(new LambdaQueryWrapper<ToolCallLog>()
                .eq(ToolCallLog::getToolName, "queryAppointment"));
        assertTrue(logCount != null && logCount > 0);

        String future = TimeSupport.formatDateTime(LocalDateTime.now().plusDays(3).withNano(0));
        ToolContext ctx1 = new ToolContext(Map.of(ToolRegistry.CTX_USER_ID, 2L,
                ToolRegistry.CTX_SESSION_ID, 1L, ToolRegistry.CTX_MESSAGE_ID, 9101L));
        Map<String, Object> proposeResult = parseMap(appointmentQueryTool.proposeCreateAppointment(
                "李娜", "集成测试艾灸", future, "AI 提案", ctx1));
        assertEquals("PROPOSED", proposeResult.get("status"));
        long actionId = ((Number) proposeResult.get("actionId")).longValue();
        PendingAction proposed = pendingActionService.get(actionId);
        assertEquals("PROPOSED", proposed.getStatus());
        assertEquals("CREATE_APPOINTMENT", proposed.getActionType());

        // 他人不能确认
        BizException denied = assertThrows(BizException.class,
                () -> pendingActionService.confirm(actionId, 3L));
        assertEquals(ErrorCode.ACCESS_DENIED, denied.getErrorCode());

        // 确认后执行并落库
        PendingAction executed = pendingActionService.confirm(actionId, 2L);
        assertEquals("EXECUTED", executed.getStatus());
        Map<String, Object> execResult = parseMap(executed.getResultJson());
        long appointmentId = ((Number) execResult.get("appointmentId")).longValue();
        AppointmentResponse appointment = appointmentService.get(appointmentId);
        assertEquals("PENDING", appointment.getStatus());
        assertEquals("李娜", appointment.getMemberName());
        assertEquals("集成测试艾灸", appointment.getProject());

        // 再次确认幂等返回已处理
        BizException processed = assertThrows(BizException.class,
                () -> pendingActionService.confirm(actionId, 2L));
        assertEquals(ErrorCode.ACTION_PROCESSED, processed.getErrorCode());

        // 状态变更提案 -> 确认
        ToolContext ctx2 = new ToolContext(Map.of(ToolRegistry.CTX_USER_ID, 2L,
                ToolRegistry.CTX_SESSION_ID, 1L, ToolRegistry.CTX_MESSAGE_ID, 9102L));
        Map<String, Object> statusProposal = parseMap(
                appointmentQueryTool.proposeUpdateAppointmentStatus(appointmentId, "CONFIRMED", ctx2));
        long statusActionId = ((Number) statusProposal.get("actionId")).longValue();
        pendingActionService.confirm(statusActionId, 2L);
        assertEquals("CONFIRMED", appointmentService.get(appointmentId).getStatus());

        // 非法流转不生成提案
        ToolContext ctx3 = new ToolContext(Map.of(ToolRegistry.CTX_USER_ID, 2L,
                ToolRegistry.CTX_SESSION_ID, 1L, ToolRegistry.CTX_MESSAGE_ID, 9103L));
        BizException illegal = assertThrows(BizException.class,
                () -> appointmentQueryTool.proposeUpdateAppointmentStatus(appointmentId, "PENDING", ctx3));
        assertEquals(ErrorCode.STATE_ERROR, illegal.getErrorCode());

        // 不存在的会员不生成提案
        BizException noMember = assertThrows(BizException.class,
                () -> appointmentQueryTool.proposeCreateAppointment("不存在的会员", "艾灸", future, "", ctx3));
        assertEquals(ErrorCode.NOT_FOUND, noMember.getErrorCode());

        // 服务单提案 -> 确认
        ToolContext ctx4 = new ToolContext(Map.of(ToolRegistry.CTX_USER_ID, 2L,
                ToolRegistry.CTX_SESSION_ID, 1L, ToolRegistry.CTX_MESSAGE_ID, 9104L));
        Map<String, Object> orderProposal = parseMap(
                serviceOrderTool.proposeCreateServiceOrder("李娜", "集成测试推拿", "王药师", null, "AI 服务单", ctx4));
        long orderActionId = ((Number) orderProposal.get("actionId")).longValue();
        PendingAction orderExecuted = pendingActionService.confirm(orderActionId, 2L);
        assertEquals("EXECUTED", orderExecuted.getStatus());
        long orderId = ((Number) parseMap(orderExecuted.getResultJson()).get("serviceOrderId")).longValue();
        ServiceOrderResponse order = serviceOrderService.get(orderId);
        assertEquals("IN_PROGRESS", order.getStatus());
        assertEquals("李娜", order.getMemberName());
        assertEquals("王药师", order.getServerName());

        // 拒绝提案后不落库、不可再确认
        ToolContext ctx5 = new ToolContext(Map.of(ToolRegistry.CTX_USER_ID, 2L,
                ToolRegistry.CTX_SESSION_ID, 1L, ToolRegistry.CTX_MESSAGE_ID, 9105L));
        Map<String, Object> rejectProposal = parseMap(
                appointmentQueryTool.proposeCreateAppointment("李娜", "集成测试取消", future, "", ctx5));
        long rejectActionId = ((Number) rejectProposal.get("actionId")).longValue();
        pendingActionService.reject(rejectActionId, 2L);
        assertEquals("REJECTED", pendingActionService.get(rejectActionId).getStatus());
        BizException rejectConfirm = assertThrows(BizException.class,
                () -> pendingActionService.confirm(rejectActionId, 2L));
        assertEquals(ErrorCode.ACTION_PROCESSED, rejectConfirm.getErrorCode());
    }

    private static Map<String, Object> data(MvcResult result) throws Exception {
        Map<String, Object> body = parseMap(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertEquals(0, ((Number) body.get("code")).intValue(), String.valueOf(body));
        return castMap(body.get("data"));
    }

    private static List<Map<String, Object>> listData(MvcResult result) throws Exception {
        return castList(data(result).get("list"));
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
        Map<String, Object> parsed = JsonUtil.parse(json, Map.class);
        assertNotNull(parsed, "JSON 解析失败: " + json);
        return parsed;
    }

    private static boolean containsId(List<Map<String, Object>> rows, long id) {
        return rows.stream().anyMatch(row -> ((Number) row.get("id")).longValue() == id);
    }
}
