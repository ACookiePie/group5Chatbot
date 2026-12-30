package edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.tool;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.AiTool;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.PendingAction;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.PendingActionService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.ToolRegistry;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.crypto.MaskUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.action.MemberActionTypes;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.CreateMemberRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.MemberResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.UpdateMemberRemarkPayload;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.service.MemberService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.support.MemberAiAccessGuard;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.support.MemberRequestValidator;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

@AiTool
@RequiredArgsConstructor
public class MemberProposalTool {

    private final MemberService memberService;
    private final PendingActionService pendingActionService;
    private final MemberAiAccessGuard accessGuard;
    private final MemberRequestValidator requestValidator;

    @Tool(name = MemberActionTypes.TOOL_PROPOSE_CREATE_MEMBER,
            description = "仅管理员可用。生成新增会员档案的待确认提案，不会直接写库。"
                    + "手机号、姓名等参数必须由用户明确提供；确认页手机号会脱敏，"
                    + "只有用户确认后才会真正新增会员。")
    public String proposeCreateMember(
            @ToolParam(description = "会员姓名，2-50 个字符") String name,
            @ToolParam(description = "11 位手机号") String phone,
            @ToolParam(description = "性别，可为空", required = false) String gender,
            @ToolParam(description = "年龄，0-150，可为空", required = false) Integer age,
            @ToolParam(description = "会员等级，可为空", required = false) String level,
            @ToolParam(description = "标签列表，可为空", required = false) List<String> tags,
            @ToolParam(description = "备注，最多 500 个字符，可为空", required = false) String remark,
            ToolContext toolContext
    ) {
        ToolContextValues context = requireContext(toolContext);
        accessGuard.requireAdmin(context.userId(), "仅管理员可生成新增会员提案");
        requireProposalContext(context);

        List<String> normalizedTags = tags == null
                ? List.of()
                : tags.stream().map(MemberProposalTool::normalize).toList();
        CreateMemberRequest request = new CreateMemberRequest(
                normalize(name),
                normalize(phone),
                normalize(gender),
                age,
                hasText(level) ? level.trim() : "普通",
                normalizedTags,
                normalize(remark)
        );
        requestValidator.validate(request);

        List<Map<String, Object>> fields = new ArrayList<>();
        fields.add(field("姓名", request.name()));
        fields.add(field("手机号", MaskUtil.maskPhone(request.phone())));
        addFieldIfPresent(fields, "性别", request.gender());
        if (request.age() != null) {
            fields.add(field("年龄", request.age()));
        }
        fields.add(field("等级", request.level()));
        if (!request.tags().isEmpty()) {
            fields.add(field("标签", String.join("、", request.tags())));
        }
        addFieldIfPresent(fields, "备注", request.remark());

        PendingAction action = pendingActionService.propose(new PendingActionService.ProposeCommand(
                context.userId(),
                context.sessionId(),
                context.messageId(),
                MemberActionTypes.TOOL_PROPOSE_CREATE_MEMBER,
                MemberActionTypes.CREATE_MEMBER,
                "新增会员：" + request.name(),
                JsonUtil.toJson(request),
                preview(fields)
        ));
        return proposalResult(action);
    }

    @Tool(name = MemberActionTypes.TOOL_PROPOSE_UPDATE_MEMBER_REMARK,
            description = "仅管理员可用。生成修改会员备注的待确认提案，不会直接写库。"
                    + "必须先明确会员 ID 和新备注；确认页会展示修改前后内容，"
                    + "只有用户确认后才会真正更新。")
    public String proposeUpdateMemberRemark(
            @ToolParam(description = "要修改备注的会员 ID") Long memberId,
            @ToolParam(description = "新备注，可为空字符串以清空备注，最多 500 个字符") String remark,
            ToolContext toolContext
    ) {
        ToolContextValues context = requireContext(toolContext);
        accessGuard.requireAdmin(context.userId(), "仅管理员可生成修改会员备注提案");
        requireProposalContext(context);

        UpdateMemberRemarkPayload payload = new UpdateMemberRemarkPayload(memberId, normalize(remark));
        requestValidator.validate(payload);
        MemberResponse member = memberService.getById(payload.memberId());

        List<Map<String, Object>> fields = new ArrayList<>();
        fields.add(field("会员", member.name()));
        Map<String, Object> remarkChange = new LinkedHashMap<>();
        remarkChange.put("label", "备注");
        remarkChange.put("before", displayValue(member.remark()));
        remarkChange.put("after", displayValue(payload.remark()));
        fields.add(remarkChange);

        PendingAction action = pendingActionService.propose(new PendingActionService.ProposeCommand(
                context.userId(),
                context.sessionId(),
                context.messageId(),
                MemberActionTypes.TOOL_PROPOSE_UPDATE_MEMBER_REMARK,
                MemberActionTypes.UPDATE_MEMBER_REMARK,
                "修改会员备注：" + member.name(),
                JsonUtil.toJson(payload),
                preview(fields)
        ));
        return proposalResult(action);
    }

    private static String proposalResult(PendingAction action) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("actionId", action.getId());
        result.put("status", action.getStatus());
        return JsonUtil.toJson(result);
    }

    private static String preview(List<Map<String, Object>> fields) {
        return JsonUtil.toJson(fields);
    }

    private static Map<String, Object> field(String label, Object value) {
        Map<String, Object> field = new LinkedHashMap<>();
        field.put("label", label);
        field.put("value", value);
        return field;
    }

    private static void addFieldIfPresent(List<Map<String, Object>> fields, String label, String value) {
        if (hasText(value)) {
            fields.add(field(label, value.trim()));
        }
    }

    private static String displayValue(String value) {
        return hasText(value) ? value.trim() : "无";
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim();
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static ToolContextValues requireContext(ToolContext toolContext) {
        Long userId = contextLong(toolContext, ToolRegistry.CTX_USER_ID);
        if (userId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, PendingActionService.MSG_MISSING_CONTEXT);
        }
        return new ToolContextValues(
                userId,
                contextLong(toolContext, ToolRegistry.CTX_SESSION_ID),
                contextLong(toolContext, ToolRegistry.CTX_MESSAGE_ID)
        );
    }

    private static void requireProposalContext(ToolContextValues context) {
        if (context.sessionId() == null || context.sessionId() <= 0
                || context.messageId() == null || context.messageId() <= 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, PendingActionService.MSG_MISSING_CONTEXT);
        }
    }

    private static Long contextLong(ToolContext toolContext, String key) {
        if (toolContext == null || toolContext.getContext() == null) {
            return null;
        }
        Object value = toolContext.getContext().get(key);
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            try {
                return Long.parseLong(text);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private record ToolContextValues(Long userId, Long sessionId, Long messageId) {
    }
}
