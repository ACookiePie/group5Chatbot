package edu.hebust.aldxxgcxy.scsx.group5.chatbot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.PendingAction;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.PendingActionService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.ToolRegistry;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.MemberResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.service.MemberService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.tool.MemberProposalTool;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.entity.UserEntity;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.mapper.UserMapper;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MemberAiIntegrationTest {

    private static final AtomicInteger PHONE_SEQ = new AtomicInteger(100);

    @Autowired
    private MemberProposalTool memberProposalTool;
    @Autowired
    private PendingActionService pendingActionService;
    @Autowired
    private MemberService memberService;
    @Autowired
    private ToolRegistry toolRegistry;
    @Autowired
    private UserMapper userMapper;

    @Test
    void adminCanProposeAndConfirmMemberCreation() {
        UserEntity admin = admin();
        ToolContext context = context(admin.getId(), 9201L);
        assertTrue(toolRegistry.hasTool("proposeCreateMember"));
        assertTrue(toolRegistry.hasTool("proposeUpdateMemberRemark"));

        String phone = nextPhone();
        Map<String, Object> proposal = parseMap(memberProposalTool.proposeCreateMember(
                "提案会员", phone, "女", 33, "金卡", "食疗，四季", "偏好电话", context));
        assertEquals("PROPOSED", proposal.get("status"));
        long actionId = ((Number) proposal.get("actionId")).longValue();
        PendingAction pending = pendingActionService.get(actionId);
        assertEquals("CREATE_MEMBER", pending.getActionType());
        assertEquals("PROPOSED", pending.getStatus());
        assertTrue(pending.getPreviewJson().contains("139****"), pending.getPreviewJson());
        assertTrue(!pending.getPreviewJson().contains(phone), pending.getPreviewJson());

        PendingAction executed = pendingActionService.confirm(actionId, admin.getId());
        assertEquals("EXECUTED", executed.getStatus());
        Map<String, Object> result = parseMap(executed.getResultJson());
        long memberId = ((Number) result.get("memberId")).longValue();
        MemberResponse member = memberService.getById(memberId);
        assertEquals("提案会员", member.name());
        assertEquals(phone, member.phone());
        assertEquals("金卡", member.level());
        assertEquals(List.of("食疗", "四季"), member.tags());
        assertEquals(33, member.age());
        assertEquals("偏好电话", member.remark());
    }

    @Test
    void adminCanProposeAndConfirmRemarkUpdate() {
        UserEntity admin = admin();
        ToolContext createContext = context(admin.getId(), 9211L);
        Map<String, Object> createProposal = parseMap(memberProposalTool.proposeCreateMember(
                "备注会员", nextPhone(), "男", 40, "银卡", "", "原备注", createContext));
        long createActionId = ((Number) createProposal.get("actionId")).longValue();
        PendingAction createdAction = pendingActionService.confirm(createActionId, admin.getId());
        long memberId = ((Number) parseMap(createdAction.getResultJson()).get("memberId")).longValue();

        ToolContext remarkContext = context(admin.getId(), 9212L);
        Map<String, Object> proposal = parseMap(
                memberProposalTool.proposeUpdateMemberRemark(memberId, "更新后的备注", remarkContext));
        assertEquals("PROPOSED", proposal.get("status"));
        long actionId = ((Number) proposal.get("actionId")).longValue();
        PendingAction pending = pendingActionService.get(actionId);
        assertEquals("UPDATE_MEMBER_REMARK", pending.getActionType());
        assertTrue(pending.getPreviewJson().contains("原备注"), pending.getPreviewJson());
        assertTrue(pending.getPreviewJson().contains("更新后的备注"), pending.getPreviewJson());

        PendingAction executed = pendingActionService.confirm(actionId, admin.getId());
        assertEquals("EXECUTED", executed.getStatus());
        assertEquals("更新后的备注", memberService.getById(memberId).remark());
    }

    @Test
    void memberProposalsRequireAdminAndValidInput() {
        ToolContext adminContext = context(admin().getId(), 9221L);
        ToolContext nonAdminContext = context(999999L, 9222L);
        BizException denied = assertThrows(BizException.class,
                () -> memberProposalTool.proposeCreateMember("越权会员", nextPhone(), "女", 20, "普通", "", "",
                        nonAdminContext));
        assertEquals(ErrorCode.FORBIDDEN, denied.getErrorCode());
        BizException badPhone = assertThrows(BizException.class,
                () -> memberProposalTool.proposeCreateMember("坏手机号", "12345", "女", 20, "普通", "", "",
                        adminContext));
        assertEquals(ErrorCode.BAD_REQUEST, badPhone.getErrorCode());
        BizException badName = assertThrows(BizException.class,
                () -> memberProposalTool.proposeCreateMember("张", nextPhone(), "女", 20, "普通", "", "",
                        adminContext));
        assertEquals(ErrorCode.BAD_REQUEST, badName.getErrorCode());
        BizException missingMember = assertThrows(BizException.class,
                () -> memberProposalTool.proposeUpdateMemberRemark(999999L, "备注", adminContext));
        assertEquals(ErrorCode.NOT_FOUND, missingMember.getErrorCode());
        BizException tooLongRemark = assertThrows(BizException.class,
                () -> memberProposalTool.proposeUpdateMemberRemark(1L, "a".repeat(501), adminContext));
        assertEquals(ErrorCode.BAD_REQUEST, tooLongRemark.getErrorCode());
    }

    private UserEntity admin() {
        UserEntity admin = userMapper.selectOne(new QueryWrapper<UserEntity>().eq("username", "admin"));
        assertNotNull(admin);
        return admin;
    }

    private static ToolContext context(long userId, long messageId) {
        return new ToolContext(Map.of(
                ToolRegistry.CTX_USER_ID, userId, ToolRegistry.CTX_SESSION_ID, 1L,
                ToolRegistry.CTX_MESSAGE_ID, messageId));
    }

    private static String nextPhone() {
        return "139" + (88000000 + PHONE_SEQ.incrementAndGet());
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> parseMap(String json) {
        return JsonUtil.parse(json, Map.class);
    }
}
