package edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.tool;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.AiTool;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.PendingAction;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.PendingActionService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.ToolRegistry;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.crypto.MaskUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.MemberResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.payload.CreateMemberPayload;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.payload.UpdateMemberRemarkPayload;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.service.MemberService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.entity.UserEntity;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.mapper.UserMapper;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

@AiTool
@RequiredArgsConstructor
public class MemberProposalTool {

    private static final Pattern PHONE = Pattern.compile("^1[3-9]\\d{9}$");

    private final MemberService memberService;
    private final PendingActionService pendingActionService;
    private final UserMapper userMapper;

    @Tool(name = "proposeCreateMember",
            description = "仅管理员可用。生成新增会员的待确认提案，不直接写库，需用户确认后才创建会员。"
                    + "参数：姓名（2-50 字）、11 位手机号、性别、年龄、等级、标签（英文或中文逗号分隔）、备注，均可选字段可为空。"
                    + "返回 actionId 与状态 PROPOSED。")
    public String proposeCreateMember(
            @ToolParam(description = "会员姓名，2-50 字") String name,
            @ToolParam(description = "11 位手机号，例如 13800138000") String phone,
            @ToolParam(description = "性别，可为空") String gender,
            @ToolParam(description = "年龄 0-150，可为空") Integer age,
            @ToolParam(description = "会员等级，最多 20 字，可为空") String level,
            @ToolParam(description = "标签，英文或中文逗号分隔，可为空") String tags,
            @ToolParam(description = "备注，最多 500 字，可为空") String remark,
            ToolContext toolContext) {
        Long userId = requireAdmin(toolContext);
        String safeName = requireText(name, "会员姓名", 2, 50);
        String safePhone = requireText(phone, "手机号", 11, 11);
        if (!PHONE.matcher(safePhone).matches()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请输入正确的 11 位手机号");
        }
        String safeGender = optionalText(gender, "性别", 10);
        if (age != null && (age < 0 || age > 150)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "年龄不能超过 0-150");
        }
        String safeLevel = optionalText(level, "会员等级", 20);
        List<String> tagList = parseTags(tags);
        String safeRemark = optionalText(remark, "备注", 500);

        CreateMemberPayload payload = new CreateMemberPayload();
        payload.setName(safeName);
        payload.setPhone(safePhone);
        payload.setGender(safeGender);
        payload.setAge(age);
        payload.setLevel(safeLevel);
        payload.setTags(tagList);
        payload.setRemark(safeRemark);

        List<Map<String, String>> preview = new ArrayList<>();
        preview.add(field("姓名", safeName));
        preview.add(field("手机号", MaskUtil.maskPhone(safePhone)));
        if (!safeGender.isEmpty()) {
            preview.add(field("性别", safeGender));
        }
        if (age != null) {
            preview.add(field("年龄", String.valueOf(age)));
        }
        if (!safeLevel.isEmpty()) {
            preview.add(field("等级", safeLevel));
        }
        if (!tagList.isEmpty()) {
            preview.add(field("标签", String.join("、", tagList)));
        }
        if (!safeRemark.isEmpty()) {
            preview.add(field("备注", safeRemark));
        }

        PendingAction action = pendingActionService.propose(new PendingActionService.ProposeCommand(
                userId, longValue(toolContext, ToolRegistry.CTX_SESSION_ID),
                longValue(toolContext, ToolRegistry.CTX_MESSAGE_ID),
                "proposeCreateMember", "CREATE_MEMBER", "新增会员",
                JsonUtil.toJson(payload), JsonUtil.toJson(preview)));
        return JsonUtil.toJson(Map.of("actionId", action.getId(), "status", action.getStatus()));
    }

    @Tool(name = "proposeUpdateMemberRemark",
            description = "仅管理员可用。生成修改会员备注的待确认提案，不直接写库，需用户确认后才会更新。"
                    + "参数：会员 id、新备注（最多 500 字，空字符串表示清空备注）。返回 actionId 与状态 PROPOSED。")
    public String proposeUpdateMemberRemark(
            @ToolParam(description = "会员 id，可通过 queryMembers 获取") Long memberId,
            @ToolParam(description = "新备注，最多 500 字；空字符串表示清空") String remark,
            ToolContext toolContext) {
        Long userId = requireAdmin(toolContext);
        if (memberId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "会员 id 不能为空");
        }
        String safeRemark = optionalText(remark, "备注", 500);
        MemberResponse member = memberService.getById(memberId);

        UpdateMemberRemarkPayload payload = new UpdateMemberRemarkPayload();
        payload.setMemberId(memberId);
        payload.setRemark(safeRemark);

        List<Map<String, String>> preview = new ArrayList<>();
        preview.add(field("会员", member.name() + "（id=" + memberId + "）"));
        preview.add(field("原备注", member.remark() == null || member.remark().isBlank() ? "无" : member.remark()));
        preview.add(field("新备注", safeRemark.isEmpty() ? "（清空）" : safeRemark));

        PendingAction action = pendingActionService.propose(new PendingActionService.ProposeCommand(
                userId, longValue(toolContext, ToolRegistry.CTX_SESSION_ID),
                longValue(toolContext, ToolRegistry.CTX_MESSAGE_ID),
                "proposeUpdateMemberRemark", "UPDATE_MEMBER_REMARK", "修改会员备注",
                JsonUtil.toJson(payload), JsonUtil.toJson(preview)));
        return JsonUtil.toJson(Map.of("actionId", action.getId(), "status", action.getStatus()));
    }

    private Long requireAdmin(ToolContext toolContext) {
        Long userId = longValue(toolContext, ToolRegistry.CTX_USER_ID);
        UserEntity user = userId == null ? null : userMapper.selectById(userId);
        if (user == null || !"admin".equalsIgnoreCase(user.getRole()) || user.getStatus() == null
                || user.getStatus() != 1) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅管理员可操作会员写提案");
        }
        return userId;
    }

    private static String requireText(String value, String label, int min, int max) {
        String text = value == null ? "" : value.trim();
        if (text.length() < min) {
            throw new BizException(ErrorCode.BAD_REQUEST, label + "长度不能少于 " + min + " 个字符");
        }
        if (text.length() > max) {
            throw new BizException(ErrorCode.BAD_REQUEST, label + "长度不能超过 " + max + " 个字符");
        }
        return text;
    }

    private static String optionalText(String value, String label, int max) {
        String text = value == null ? "" : value.trim();
        if (text.length() > max) {
            throw new BizException(ErrorCode.BAD_REQUEST, label + "最多 " + max + " 个字符");
        }
        return text;
    }

    private static List<String> parseTags(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        List<String> tags = new ArrayList<>();
        for (String part : raw.split("[,，]")) {
            String tag = part.trim();
            if (tag.isEmpty()) {
                continue;
            }
            if (tag.length() > 20) {
                throw new BizException(ErrorCode.BAD_REQUEST, "单个标签最多 20 个字符");
            }
            if (!tags.contains(tag)) {
                tags.add(tag);
            }
        }
        if (tags.size() > 10) {
            throw new BizException(ErrorCode.BAD_REQUEST, "标签最多 10 个");
        }
        return tags;
    }

    private static Map<String, String> field(String label, String value) {
        Map<String, String> item = new LinkedHashMap<>();
        item.put("label", label);
        item.put("value", value == null ? "" : value);
        return item;
    }

    private static Long longValue(ToolContext toolContext, String key) {
        if (toolContext == null || toolContext.getContext() == null) {
            return null;
        }
        Object value = toolContext.getContext().get(key);
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            try {
                return Long.parseLong(text.trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }
}
