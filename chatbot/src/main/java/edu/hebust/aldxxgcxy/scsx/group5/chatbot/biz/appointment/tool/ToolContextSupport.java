package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.tool;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.PendingActionService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.ToolRegistry;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.MemberBrief;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.service.MemberService;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.ai.chat.model.ToolContext;

final class ToolContextSupport {

    private ToolContextSupport() {
    }

    static Long longValue(ToolContext toolContext, String key) {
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

    static Long requireUserId(ToolContext toolContext) {
        Long userId = longValue(toolContext, ToolRegistry.CTX_USER_ID);
        if (userId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, PendingActionService.MSG_MISSING_CONTEXT);
        }
        return userId;
    }

    /**
     * 优先按 memberId 定位；未提供时按姓名唯一匹配，同名时把候选（脱敏手机号、等级）反馈给模型追问用户。
     */
    static MemberBrief requireMember(MemberService memberService, Long memberId, String memberName) {
        if (memberId != null) {
            return memberService.requireBrief(memberId);
        }
        if (memberName == null || memberName.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "会员ID与会员姓名至少提供一个");
        }
        String name = memberName.trim();
        List<MemberBrief> found = memberService.findBriefsByExactName(name);
        if (found.isEmpty()) {
            throw new BizException(ErrorCode.NOT_FOUND, "未找到会员：" + name + "，请先在会员档案中创建");
        }
        if (found.size() == 1) {
            return found.get(0);
        }
        String candidates = found.stream()
                .map(item -> "id=" + item.id() + " 手机=" + item.phoneMasked()
                        + " 等级=" + (item.level() == null || item.level().isBlank() ? "普通" : item.level()))
                .collect(Collectors.joining("；"));
        throw new BizException(ErrorCode.STATE_ERROR,
                "存在多个同名会员「" + name + "」：" + candidates + "。请让用户确认后传入 memberId");
    }
}
