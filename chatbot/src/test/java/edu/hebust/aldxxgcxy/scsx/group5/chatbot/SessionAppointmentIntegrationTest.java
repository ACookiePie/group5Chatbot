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
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.tool.AppointmentQueryTool;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.tool.ServiceOrderTool;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.entity.ChatMessage;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.service.ChatMessageService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.service.ChatSessionService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.support.TimeSupport;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.entity.MemberEntity;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.mapper.MemberMapper;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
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
class SessionAppointmentIntegrationTest {

    private static final AtomicInteger PHONE_SEQ = new AtomicInteger(1000);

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
    @Autowired
    private MemberMapper memberMapper;

    private record TestUser(long id, String token) {
    }

    private record TestMember(long id, String name) {
    }

    @Test
    void sessionCrudOwnershipAndHistory() throws Exception {
        TestUser u2 = register("sess_owner_a");
        TestUser u3 = register("sess_owner_b");

        MvcResult created = mockMvc.perform(post("/api/sessions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("title", "测试会话A", "model", "qwen-plus"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.title").value("测试会话A"))
                .andReturn();
        long sid = ((Number) data(created).get("id")).longValue();

        // 标题搜索（%（/_ 按字面匹配）
        MvcResult searched = mockMvc.perform(get("/api/sessions").param("keyword", "测试会话A")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token()))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(1, ((Number) data(searched).get("total")).intValue());
        MvcResult wildcardSearched = mockMvc.perform(get("/api/sessions").param("keyword", "%")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token()))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(0, ((Number) data(wildcardSearched).get("total")).intValue());

        // 重命名（PUT 全量与 /rename）
        mockMvc.perform(put("/api/sessions/" + sid)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("title", "改名后的会话"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("改名后的会话"));
        mockMvc.perform(put("/api/sessions/" + sid + "/rename")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("title", "新名字"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("新名字"));

        // 置顶排最前
        mockMvc.perform(put("/api/sessions/" + sid)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("pinned", 1))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pinned").value(1));
        MvcResult listed = mockMvc.perform(get("/api/sessions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token()))
                .andExpect(status().isOk())
                .andReturn();
        List<Map<String, Object>> sessions = listData(listed);
        assertFalse(sessions.isEmpty());
        assertEquals(sid, ((Number) sessions.get(0).get("id")).longValue());

        // 归属校验：他人访问返回 403 / 40301
        mockMvc.perform(get("/api/sessions/" + sid)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u3.token()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
        mockMvc.perform(put("/api/sessions/" + sid)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u3.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("title", "越权改名"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
        mockMvc.perform(delete("/api/sessions/" + sid)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u3.token()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
        mockMvc.perform(get("/api/sessions/" + sid + "/messages")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u3.token()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));

        // 消息历史：写入两条，按 id 倒序分页
        ChatMessage userMsg = messageService.appendUserMessage(sid, u2.id(), "你好，黄芪有什么功效", "qwen-plus", List.of());
        ChatMessage assistantMsg = messageService.appendAssistantMessage(sid, u2.id(), "qwen-plus");
        messageService.updateAssistantMessage(sid, u2.id(), assistantMsg.getId(), "黄芪补气升阳", "success", null,
                12, 34, List.of(Map.of("knowledgeId", 1, "name", "黄芪", "summary", "补气升阳", "source", "《中国药典》")));

        MvcResult msgPage1 = mockMvc.perform(get("/api/sessions/" + sid + "/messages")
                        .param("page", "1").param("size", "1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token()))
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
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token()))
                .andExpect(status().isOk())
                .andReturn();
        List<Map<String, Object>> secondPage = castList(data(msgPage2).get("list"));
        assertEquals(userMsg.getId(), ((Number) secondPage.get(0).get("id")).longValue());
        assertEquals("user", secondPage.get(0).get("role"));

        // 写入边界：他人 / 越权更新 / 非助手消息 / 跨会话 anchor
        BizException otherWrite = assertThrows(BizException.class,
                () -> messageService.appendUserMessage(sid, u3.id(), "越权写入", "qwen-plus", null));
        assertEquals(ErrorCode.ACCESS_DENIED, otherWrite.getErrorCode());
        BizException otherUpdate = assertThrows(BizException.class,
                () -> messageService.updateAssistantMessage(sid, u3.id(), assistantMsg.getId(), "越权", "success",
                        null, null, null, null));
        assertEquals(ErrorCode.ACCESS_DENIED, otherUpdate.getErrorCode());
        BizException notAssistant = assertThrows(BizException.class,
                () -> messageService.updateAssistantMessage(sid, u2.id(), userMsg.getId(), "改用户消息", "success",
                        null, null, null, null));
        assertEquals(ErrorCode.BAD_REQUEST, notAssistant.getErrorCode());

        // 默认标题在首条消息后自动摘要
        MvcResult autoCreated = mockMvc.perform(post("/api/sessions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andReturn();
        long autoSid = ((Number) data(autoCreated).get("id")).longValue();
        assertEquals("新对话", data(autoCreated).get("title"));
        messageService.appendUserMessage(autoSid, u2.id(), "请介绍一下黄芪的功效与日常养生建议", "qwen-plus", null);
        String autoTitle = sessionService.get(autoSid, u2.id()).getTitle();
        assertNotEquals("新对话", autoTitle);
        assertTrue(autoTitle.length() <= 20);
        BizException crossAnchor = assertThrows(BizException.class,
                () -> messageService.supersedeFrom(sid, messageService.listRecent(autoSid, 1).get(0).getId()));
        assertEquals(ErrorCode.NOT_FOUND, crossAnchor.getErrorCode());

        // supersede 后的旧消息默认不在历史中显示，调试参数可包含
        messageService.appendAssistantMessage(sid, u2.id(), "qwen-plus");
        assertTrue(messageService.supersedeFrom(sid, userMsg.getId()) >= 1);
        MvcResult filtered = mockMvc.perform(get("/api/sessions/" + sid + "/messages")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token()))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(1, ((Number) data(filtered).get("total")).intValue());
        MvcResult included = mockMvc.perform(get("/api/sessions/" + sid + "/messages")
                        .param("includeSuperseded", "true")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token()))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(3, ((Number) data(included).get("total")).intValue());
        assertEquals(1, messageService.listRecent(sid, 10).size());

        // 归档后默认列表不显示，归档列表可见，且不能再写消息
        mockMvc.perform(put("/api/sessions/" + sid)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("archived", 1))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.archived").value(1));
        BizException archivedWrite = assertThrows(BizException.class,
                () -> messageService.appendAssistantMessage(sid, u2.id(), "qwen-plus"));
        assertEquals(ErrorCode.STATE_ERROR, archivedWrite.getErrorCode());
        MvcResult defaultList = mockMvc.perform(get("/api/sessions").param("keyword", "新名字")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token()))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(0, ((Number) data(defaultList).get("total")).intValue());
        MvcResult archivedList = mockMvc.perform(get("/api/sessions").param("keyword", "新名字").param("archived", "1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token()))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(1, ((Number) data(archivedList).get("total")).intValue());

        // 逻辑删除：列表与详情不可见，消息接口返回不存在
        mockMvc.perform(delete("/api/sessions/" + sid)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        mockMvc.perform(get("/api/sessions/" + sid)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40400));
        mockMvc.perform(get("/api/sessions/" + sid + "/messages")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40400));
        MvcResult afterDelete = mockMvc.perform(get("/api/sessions").param("keyword", "新名字")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token()))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(0, ((Number) data(afterDelete).get("total")).intValue());
    }

    @Test
    void appointmentCrudStatusAndValidation() throws Exception {
        TestUser u2 = register("appt_user_a");
        TestMember member1 = createMember("测试会员甲");
        TestMember member2 = createMember("测试会员乙");
        String future = TimeSupport.formatDateTime(LocalDateTime.now().plusDays(2).withNano(0));
        String isoFuture = LocalDateTime.now().plusDays(2).withNano(0).toString();
        String past = TimeSupport.formatDateTime(LocalDateTime.now().minusHours(1).withNano(0));

        MvcResult created = mockMvc.perform(post("/api/appointments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "memberId", member1.id(), "project", "集成测试艾灸", "appointTime", future,
                                "remark", "测试备注"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.memberName").value("测试会员甲"))
                .andReturn();
        long id = ((Number) data(created).get("id")).longValue();

        // ISO 本地时间也兼容
        mockMvc.perform(post("/api/appointments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "memberId", member1.id(), "project", "ISO时间预约", "appointTime", isoFuture))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        // 预约时间不能早于当前时间
        mockMvc.perform(post("/api/appointments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "memberId", member1.id(), "project", "过去时间", "appointTime", past))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
        // 会员必须存在
        mockMvc.perform(post("/api/appointments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "memberId", 999999, "project", "无会员", "appointTime", future))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40400));

        // 状态流转：PENDING -> CONFIRMED -> DONE
        mockMvc.perform(put("/api/appointments/" + id + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("status", "CONFIRMED"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"));
        mockMvc.perform(put("/api/appointments/" + id + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("status", "DONE"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DONE"));
        // 已完成不能回退
        mockMvc.perform(put("/api/appointments/" + id + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("status", "PENDING"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));
        // 已完成不可修改、不可删除
        mockMvc.perform(put("/api/appointments/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "memberId", member1.id(), "project", "改项目", "appointTime", future))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));
        mockMvc.perform(delete("/api/appointments/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));

        // 列表筛选：日期范围 + 状态 + 会员；通配符按字面匹配
        MvcResult listed = mockMvc.perform(get("/api/appointments")
                        .param("dateStart", LocalDate.now().toString())
                        .param("dateEnd", LocalDate.now().plusDays(5).toString())
                        .param("status", "DONE")
                        .param("memberId", String.valueOf(member1.id()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token()))
                .andExpect(status().isOk())
                .andReturn();
        assertTrue(containsId(listData(listed), id));
        MvcResult wildcard = mockMvc.perform(get("/api/appointments")
                        .param("memberName", "%")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token()))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(0, ((Number) data(wildcard).get("total")).intValue());

        // 待确认可取消并可删除
        MvcResult created2 = mockMvc.perform(post("/api/appointments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "memberId", member2.id(), "project", "集成测试推拿", "appointTime", future))))
                .andExpect(status().isOk())
                .andReturn();
        long id2 = ((Number) data(created2).get("id")).longValue();
        mockMvc.perform(put("/api/appointments/" + id2 + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("status", "CANCELLED"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));
        mockMvc.perform(put("/api/appointments/" + id2 + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("status", "CONFIRMED"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));
        mockMvc.perform(delete("/api/appointments/" + id2)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/appointments/" + id2)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40400));
    }

    @Test
    void appointmentMemberNameFollowsRenameAndDeletedMember() throws Exception {
        TestUser user = register("appt_member_rename");
        TestMember member = createMember("预约改名前");
        String future = TimeSupport.formatDateTime(LocalDateTime.now().plusDays(2).withNano(0));

        MvcResult created = mockMvc.perform(post("/api/appointments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "memberId", member.id(), "project", "改名校验预约", "appointTime", future))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.memberName").value("预约改名前"))
                .andReturn();
        long appointmentId = ((Number) data(created).get("id")).longValue();

        MemberEntity rename = new MemberEntity();
        rename.setId(member.id());
        rename.setName("预约改名后");
        memberMapper.updateById(rename);

        mockMvc.perform(get("/api/appointments/" + appointmentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.memberName").value("预约改名后"));
        MvcResult byNewName = mockMvc.perform(get("/api/appointments")
                        .param("memberName", "预约改名后")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.token()))
                .andExpect(status().isOk())
                .andReturn();
        assertTrue(containsId(listData(byNewName), appointmentId));
        MvcResult byOldName = mockMvc.perform(get("/api/appointments")
                        .param("memberName", "预约改名前")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.token()))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(0, ((Number) data(byOldName).get("total")).intValue());

        memberMapper.deleteById(member.id());
        mockMvc.perform(get("/api/appointments/" + appointmentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.memberName").value("预约改名后"));
        MvcResult afterDelete = mockMvc.perform(get("/api/appointments")
                        .param("memberName", "预约改名后")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.token()))
                .andExpect(status().isOk())
                .andReturn();
        assertTrue(containsId(listData(afterDelete), appointmentId));
    }

    @Test
    void serviceOrderCrudStatusAndMemberNameEscaping() throws Exception {
        TestUser u2 = register("order_user_a");
        TestMember member = createMember("测试会员丙");
        String now = TimeSupport.formatDateTime(LocalDateTime.now().withNano(0));

        MvcResult created = mockMvc.perform(post("/api/service-orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "memberId", member.id(), "project", "集成测试服务", "serverName", "王药师",
                                "startTime", now, "materialNote", "测试耗材"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.data.memberName").value("测试会员丙"))
                .andReturn();
        long id = ((Number) data(created).get("id")).longValue();

        // 字段校验
        Map<String, Object> missingServer = new LinkedHashMap<>();
        missingServer.put("memberId", member.id());
        missingServer.put("project", "缺服务人");
        missingServer.put("startTime", now);
        mockMvc.perform(post("/api/service-orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(missingServer)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
        // 会员必须存在
        mockMvc.perform(post("/api/service-orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "memberId", 999999, "project", "无会员", "serverName", "王药师", "startTime", now))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40400));

        // 进行中可改
        mockMvc.perform(put("/api/service-orders/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "memberId", member.id(), "project", "集成测试服务", "serverName", "李药师",
                                "startTime", now, "materialNote", "改后耗材"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.serverName").value("李药师"))
                .andExpect(jsonPath("$.data.materialNote").value("改后耗材"));

        // 进行中不可删
        mockMvc.perform(delete("/api/service-orders/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));

        // IN_PROGRESS -> DONE，终态不可再流转、不可改
        mockMvc.perform(put("/api/service-orders/" + id + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("status", "DONE"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DONE"));
        mockMvc.perform(put("/api/service-orders/" + id + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("status", "CANCELLED"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));
        mockMvc.perform(put("/api/service-orders/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "memberId", member.id(), "project", "改项目", "serverName", "王药师",
                                "startTime", now))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));

        // 已完成可删
        mockMvc.perform(delete("/api/service-orders/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token()))
                .andExpect(status().isOk());

        // 进行中可取消，列表按会员姓名与状态查到
        MvcResult created2 = mockMvc.perform(post("/api/service-orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "memberId", member.id(), "project", "集成测试服务2", "serverName", "王药师",
                                "startTime", now))))
                .andExpect(status().isOk())
                .andReturn();
        long id2 = ((Number) data(created2).get("id")).longValue();
        mockMvc.perform(put("/api/service-orders/" + id2 + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("status", "CANCELLED"))))
                .andExpect(status().isOk());
        MvcResult listed = mockMvc.perform(get("/api/service-orders")
                        .param("memberName", "测试会员丙")
                        .param("status", "CANCELLED")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token()))
                .andExpect(status().isOk())
                .andReturn();
        assertTrue(containsId(listData(listed), id2));

        // LIKE 通配符不能导致全表匹配；按字面姓名仍可命中
        MvcResult percent = mockMvc.perform(get("/api/service-orders")
                        .param("memberName", "%")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token()))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(0, ((Number) data(percent).get("total")).intValue());
        MvcResult underscore = mockMvc.perform(get("/api/service-orders")
                        .param("memberName", "_")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token()))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(0, ((Number) data(underscore).get("total")).intValue());

        TestMember special = createMember("测试_下划线%会员");
        mockMvc.perform(post("/api/service-orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "memberId", special.id(), "project", "特殊姓名服务", "serverName", "王药师",
                                "startTime", now))))
                .andExpect(status().isOk());
        MvcResult literal = mockMvc.perform(get("/api/service-orders")
                        .param("memberName", "_下划线%")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token()))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(1, ((Number) data(literal).get("total")).intValue());

        mockMvc.perform(delete("/api/service-orders/" + id2)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token()))
                .andExpect(status().isOk());
    }

    @Test
    void serviceOrderKeepsMemberNameAfterMemberDeleted() throws Exception {
        TestUser u2 = register("order_deleted_member");
        TestMember member = createMember("历史会员");
        String now = TimeSupport.formatDateTime(LocalDateTime.now().withNano(0));

        MvcResult created = mockMvc.perform(post("/api/service-orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "memberId", member.id(), "project", "历史服务",
                                "serverName", "王药师", "startTime", now))))
                .andExpect(status().isOk())
                .andReturn();
        long orderId = ((Number) data(created).get("id")).longValue();

        memberMapper.deleteById(member.id());

        mockMvc.perform(get("/api/service-orders/" + orderId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.memberName").value("历史会员"));
        MvcResult listed = mockMvc.perform(get("/api/service-orders")
                        .param("memberName", "历史会员")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token()))
                .andExpect(status().isOk())
                .andReturn();
        assertTrue(containsId(listData(listed), orderId));
    }

    @Test
    void aiToolsProposeConfirmAndMemberOptions() throws Exception {
        TestUser u2 = register("ai_user_a");
        TestMember member = createMember("测试AI会员");
        TestMember sameName1 = createMember("同名会员");
        TestMember sameName2 = createMember("同名会员");

        // 普通登录用户可读会员选项，手机号脱敏且不泄露备注/明文手机号
        MvcResult optionsResult = mockMvc.perform(get("/api/members/options")
                        .param("keyword", "测试AI会员")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(member.id()))
                .andExpect(jsonPath("$.data[0].name").value("测试AI会员"))
                .andExpect(jsonPath("$.data[0].phoneMasked").isNotEmpty())
                .andExpect(jsonPath("$.data[0].level").value("普通"))
                .andReturn();
        String optionsBody = optionsResult.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertFalse(optionsBody.contains("\"phone\""), optionsBody);
        assertFalse(optionsBody.contains("\"remark\""), optionsBody);
        assertTrue(optionsBody.contains("****"), optionsBody);
        mockMvc.perform(get("/api/members/options")
                        .param("keyword", "%")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + u2.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));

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
                "dateStart", "", "dateEnd", "", "status", "PENDING", "memberName", "测试AI会员"));
        String queryOutput = queryCallback.call(queryInput,
                new ToolContext(Map.of(ToolRegistry.CTX_USER_ID, u2.id(), ToolRegistry.CTX_SESSION_ID, 1L,
                        ToolRegistry.CTX_MESSAGE_ID, 9001L)));
        Long logCount = toolCallLogMapper.selectCount(new LambdaQueryWrapper<ToolCallLog>()
                .eq(ToolCallLog::getToolName, "queryAppointment"));
        assertTrue(logCount != null && logCount > 0);
        assertNotNull(queryOutput);

        // 同名会员返回候选提示，要求模型追问 memberId
        String future = TimeSupport.formatDateTime(LocalDateTime.now().plusDays(3).withNano(0));
        ToolContext missingContext = new ToolContext(Map.of(ToolRegistry.CTX_USER_ID, u2.id()));
        BizException missing = assertThrows(BizException.class,
                () -> appointmentQueryTool.proposeCreateAppointment(member.id(), null, "缺少上下文",
                        future, "", missingContext));
        assertEquals(ErrorCode.BAD_REQUEST, missing.getErrorCode());
        ToolContext missingUserContext = new ToolContext(Map.of(
                ToolRegistry.CTX_SESSION_ID, 1L, ToolRegistry.CTX_MESSAGE_ID, 9100L));
        BizException missingUser = assertThrows(BizException.class,
                () -> appointmentQueryTool.proposeCreateAppointment(member.id(), null, "缺少用户上下文",
                        future, "", missingUserContext));
        assertEquals(ErrorCode.BAD_REQUEST, missingUser.getErrorCode());
        assertTrue(missingUser.getMessage().contains(PendingActionService.MSG_MISSING_CONTEXT));
        ToolContext ctx1 = new ToolContext(Map.of(ToolRegistry.CTX_USER_ID, u2.id(),
                ToolRegistry.CTX_SESSION_ID, 1L, ToolRegistry.CTX_MESSAGE_ID, 9101L));
        BizException ambiguous = assertThrows(BizException.class,
                () -> appointmentQueryTool.proposeCreateAppointment(null, "同名会员", "集成测试艾灸", future,
                        "AI 提案", ctx1));
        assertEquals(ErrorCode.STATE_ERROR, ambiguous.getErrorCode());
        assertTrue(ambiguous.getMessage().contains("id=" + sameName1.id()), ambiguous.getMessage());
        assertTrue(ambiguous.getMessage().contains("id=" + sameName2.id()), ambiguous.getMessage());
        assertTrue(ambiguous.getMessage().contains("memberId"), ambiguous.getMessage());

        // 明确 memberId（优先）后可生成提案；时间兼容 ISO 格式
        String isoFuture = LocalDateTime.now().plusDays(3).withNano(0).toString();
        Map<String, Object> proposeResult = parseMap(appointmentQueryTool.proposeCreateAppointment(
                member.id(), null, "集成测试艾灸", isoFuture, "AI 提案", ctx1));
        assertEquals("PROPOSED", proposeResult.get("status"));
        long actionId = ((Number) proposeResult.get("actionId")).longValue();
        PendingAction proposed = pendingActionService.get(actionId);
        assertEquals("PROPOSED", proposed.getStatus());
        assertEquals("CREATE_APPOINTMENT", proposed.getActionType());

        // 他人不能确认
        BizException denied = assertThrows(BizException.class,
                () -> pendingActionService.confirm(actionId, u2.id() + 1000));
        assertEquals(ErrorCode.ACCESS_DENIED, denied.getErrorCode());

        // 确认后执行并落库
        PendingAction executed = pendingActionService.confirm(actionId, u2.id());
        assertEquals("EXECUTED", executed.getStatus());
        Map<String, Object> execResult = parseMap(executed.getResultJson());
        long appointmentId = ((Number) execResult.get("appointmentId")).longValue();
        AppointmentResponse appointment = appointmentService.get(appointmentId);
        assertEquals("PENDING", appointment.getStatus());
        assertEquals("测试AI会员", appointment.getMemberName());
        assertEquals("集成测试艾灸", appointment.getProject());

        // 再次确认幂等返回已处理
        BizException processed = assertThrows(BizException.class,
                () -> pendingActionService.confirm(actionId, u2.id()));
        assertEquals(ErrorCode.ACTION_PROCESSED, processed.getErrorCode());

        // 状态变更提案 -> 确认
        ToolContext ctx2 = new ToolContext(Map.of(ToolRegistry.CTX_USER_ID, u2.id(),
                ToolRegistry.CTX_SESSION_ID, 1L, ToolRegistry.CTX_MESSAGE_ID, 9102L));
        Map<String, Object> statusProposal = parseMap(
                appointmentQueryTool.proposeUpdateAppointmentStatus(appointmentId, "CONFIRMED", ctx2));
        long statusActionId = ((Number) statusProposal.get("actionId")).longValue();
        pendingActionService.confirm(statusActionId, u2.id());
        assertEquals("CONFIRMED", appointmentService.get(appointmentId).getStatus());

        // 非法流转不生成提案
        ToolContext ctx3 = new ToolContext(Map.of(ToolRegistry.CTX_USER_ID, u2.id(),
                ToolRegistry.CTX_SESSION_ID, 1L, ToolRegistry.CTX_MESSAGE_ID, 9103L));
        BizException illegal = assertThrows(BizException.class,
                () -> appointmentQueryTool.proposeUpdateAppointmentStatus(appointmentId, "PENDING", ctx3));
        assertEquals(ErrorCode.STATE_ERROR, illegal.getErrorCode());

        // 不存在的会员不生成提案
        BizException noMember = assertThrows(BizException.class,
                () -> appointmentQueryTool.proposeCreateAppointment(null, "不存在的会员", "艾灸", future, "", ctx3));
        assertEquals(ErrorCode.NOT_FOUND, noMember.getErrorCode());

        // 服务单提案（按 memberId） -> 确认
        ToolContext ctx4 = new ToolContext(Map.of(ToolRegistry.CTX_USER_ID, u2.id(),
                ToolRegistry.CTX_SESSION_ID, 1L, ToolRegistry.CTX_MESSAGE_ID, 9104L));
        Map<String, Object> orderProposal = parseMap(
                serviceOrderTool.proposeCreateServiceOrder(member.id(), null, "集成测试推拿", "王药师", null,
                        "AI 服务单", ctx4));
        long orderActionId = ((Number) orderProposal.get("actionId")).longValue();
        PendingAction orderExecuted = pendingActionService.confirm(orderActionId, u2.id());
        assertEquals("EXECUTED", orderExecuted.getStatus());
        long orderId = ((Number) parseMap(orderExecuted.getResultJson()).get("serviceOrderId")).longValue();
        ServiceOrderResponse order = serviceOrderService.get(orderId);
        assertEquals("IN_PROGRESS", order.getStatus());
        assertEquals("测试AI会员", order.getMemberName());
        assertEquals("王药师", order.getServerName());

        // 拒绝提案后不落库、不可再确认
        ToolContext ctx5 = new ToolContext(Map.of(ToolRegistry.CTX_USER_ID, u2.id(),
                ToolRegistry.CTX_SESSION_ID, 1L, ToolRegistry.CTX_MESSAGE_ID, 9105L));
        Map<String, Object> rejectProposal = parseMap(
                appointmentQueryTool.proposeCreateAppointment(member.id(), null, "集成测试取消", future, "", ctx5));
        long rejectActionId = ((Number) rejectProposal.get("actionId")).longValue();
        pendingActionService.reject(rejectActionId, u2.id());
        assertEquals("REJECTED", pendingActionService.get(rejectActionId).getStatus());
        BizException rejectConfirm = assertThrows(BizException.class,
                () -> pendingActionService.confirm(rejectActionId, u2.id()));
        assertEquals(ErrorCode.ACTION_PROCESSED, rejectConfirm.getErrorCode());

        // 时间解析兼容 ISO 本地时间
        assertEquals(LocalDateTime.of(2027, 1, 2, 3, 4, 5),
                TimeSupport.parseDateTime("2027-01-02T03:04:05", "时间"));
    }

    @Test
    void updateUserMessageOwnershipAndState() throws Exception {
        TestUser owner = register("edit_owner");
        TestUser other = register("edit_other");
        MvcResult created = mockMvc.perform(post("/api/sessions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andReturn();
        long sid = ((Number) data(created).get("id")).longValue();
        ChatMessage first = messageService.appendUserMessage(sid, owner.id(), "首条消息", "qwen-plus", null);
        ChatMessage target = messageService.appendUserMessage(sid, owner.id(), "原问题", "qwen-plus", List.of("/uploads/a.png"));
        ChatMessage assistant = messageService.appendAssistantMessage(sid, owner.id(), "qwen-plus");

        ChatMessage updated = messageService.updateUserMessage(sid, owner.id(), target.getId(),
                "修改后的问题", "deepseek-chat", List.of("/uploads/b.png", "/uploads/c.png"));
        assertEquals("修改后的问题", updated.getContent());
        assertEquals("deepseek-chat", updated.getModel());
        assertTrue(updated.getImageUrls().contains("/uploads/b.png"));
        assertTrue(updated.getImageUrls().contains("/uploads/c.png"));
        assertEquals("deepseek-chat", sessionService.get(sid, owner.id()).getModel());
        assertEquals("首条消息", messageService.listRecent(sid, 10).get(0).getContent());
        assertEquals("修改后的问题", messageService.listRecent(sid, 10).get(1).getContent());

        ChatMessage keepImage = messageService.updateUserMessage(sid, owner.id(), target.getId(),
                "只改文字", null, null);
        assertEquals("只改文字", keepImage.getContent());
        assertEquals("deepseek-chat", keepImage.getModel());
        assertTrue(keepImage.getImageUrls().contains("/uploads/b.png"));

        ChatMessage cleared = messageService.updateUserMessage(sid, owner.id(), target.getId(),
                "清空图片", "deepseek-chat", List.of());
        assertEquals("清空图片", cleared.getContent());
        assertTrue(cleared.getImageUrls() == null || cleared.getImageUrls().isEmpty());
        assertEquals("清空图片", messageService.listRecent(sid, 10).get(1).getContent());

        BizException otherOwner = assertThrows(BizException.class,
                () -> messageService.updateUserMessage(sid, other.id(), target.getId(), "越权", "qwen-plus", null));
        assertEquals(ErrorCode.ACCESS_DENIED, otherOwner.getErrorCode());
        BizException notUser = assertThrows(BizException.class,
                () -> messageService.updateUserMessage(sid, owner.id(), assistant.getId(), "改助手", "qwen-plus", null));
        assertEquals(ErrorCode.BAD_REQUEST, notUser.getErrorCode());
        BizException nullId = assertThrows(BizException.class,
                () -> messageService.updateUserMessage(sid, owner.id(), null, "空 ID", "qwen-plus", null));
        assertEquals(ErrorCode.BAD_REQUEST, nullId.getErrorCode());

        assertTrue(messageService.supersedeFrom(sid, first.getId()) >= 1);
        BizException superseded = assertThrows(BizException.class,
                () -> messageService.updateUserMessage(sid, owner.id(), target.getId(), "再改", "qwen-plus", null));
        assertEquals(ErrorCode.STATE_ERROR, superseded.getErrorCode());

        MvcResult archivedCreated = mockMvc.perform(post("/api/sessions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andReturn();
        long archivedSid = ((Number) data(archivedCreated).get("id")).longValue();
        ChatMessage archivedMsg = messageService.appendUserMessage(archivedSid, owner.id(), "归档前消息", "qwen-plus", null);
        mockMvc.perform(put("/api/sessions/" + archivedSid)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of("archived", 1))))
                .andExpect(status().isOk());
        BizException archived = assertThrows(BizException.class,
                () -> messageService.updateUserMessage(archivedSid, owner.id(), archivedMsg.getId(), "归档编辑", "qwen-plus", null));
        assertEquals(ErrorCode.STATE_ERROR, archived.getErrorCode());

        MvcResult atomicCreated = mockMvc.perform(post("/api/sessions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andReturn();
        long atomicSid = ((Number) data(atomicCreated).get("id")).longValue();
        ChatMessage atomicTarget = messageService.appendUserMessage(atomicSid, owner.id(), "原子编辑前", "qwen-plus", null);
        messageService.appendUserMessage(atomicSid, owner.id(), "会被替换的后续消息", "qwen-plus", null);
        ChatMessage atomicUpdated = messageService.updateUserMessageAndSupersede(atomicSid, owner.id(),
                atomicTarget.getId(), "原子编辑后", "qwen-plus", List.of());
        assertEquals("原子编辑后", atomicUpdated.getContent());
        assertEquals(1, messageService.listRecent(atomicSid, 10).size());
        assertEquals("原子编辑后", messageService.listRecent(atomicSid, 10).get(0).getContent());
    }

    @Test
    void recoverStuckStreamingMessageMarksErrorAndTerminalUpdateIsGuarded() throws Exception {
        TestUser owner = register("stream_recover");
        MvcResult created = mockMvc.perform(post("/api/sessions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andReturn();
        long sid = ((Number) data(created).get("id")).longValue();
        ChatMessage userMsg = messageService.appendUserMessage(sid, owner.id(), "问题", "qwen-plus", null);
        ChatMessage assistant = messageService.appendAssistantMessage(sid, owner.id(), "qwen-plus");

        assertTrue(messageService.recoverStuckStreamingMessages() >= 1);
        ChatMessage recovered = messageService.listRecent(sid, 10).stream()
                .filter(item -> item.getId().equals(assistant.getId()))
                .findFirst().orElseThrow();
        assertEquals("error", recovered.getStatus());
        assertEquals("服务重启，流式响应已中断", recovered.getErrorMsg());
        // 已被回收为终态的消息不再允许再次写终态，返回 null 且不覆盖
        assertEquals(null, messageService.updateAssistantMessage(sid, owner.id(), assistant.getId(),
                "迟到内容", "success", null, 1, 1, null));
        assertEquals("error", java.util.Objects.requireNonNull(messageService.listRecent(sid, 10).stream()
                .filter(item -> item.getId().equals(assistant.getId())).findFirst().orElse(null)).getStatus());
        assertNotNull(userMsg.getId());
    }

    private TestUser register(String username) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonUtil.toJson(Map.of(
                                "username", username,
                                "password", "Herbal123",
                                "nickname", "测试用户"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn();
        Map<String, Object> payload = data(result);
        String token = (String) payload.get("token");
        Map<String, Object> user = castMap(payload.get("user"));
        long userId = ((Number) user.get("id")).longValue();
        return new TestUser(userId, token);
    }

    private TestMember createMember(String name) {
        MemberEntity entity = new MemberEntity();
        entity.setName(name);
        entity.setPhone(String.valueOf(13911110000L + PHONE_SEQ.incrementAndGet()));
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
        return new TestMember(entity.getId(), entity.getName());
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
