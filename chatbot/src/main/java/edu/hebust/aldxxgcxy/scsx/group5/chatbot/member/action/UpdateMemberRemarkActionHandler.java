package edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.action;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.ActionHandler;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.PendingAction;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.aspect.AuditLog;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.MemberResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.UpdateMemberRemarkPayload;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.service.MemberService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.support.MemberAiAccessGuard;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.support.MemberRequestValidator;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class UpdateMemberRemarkActionHandler implements ActionHandler {

    private final MemberService memberService;
    private final MemberAiAccessGuard accessGuard;
    private final MemberRequestValidator requestValidator;

    @Override
    public String actionType() {
        return MemberActionTypes.UPDATE_MEMBER_REMARK;
    }

    @Override
    @AuditLog(module = "ASSISTANT", action = "EXECUTE")
    public String execute(PendingAction action) {
        accessGuard.requireAdmin(action.getUserId(), "仅管理员可执行修改会员备注操作");
        UpdateMemberRemarkPayload payload = JsonUtil.parse(action.getPayloadJson(), UpdateMemberRemarkPayload.class);
        if (payload == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "待确认的会员备注参数无效");
        }
        requestValidator.validate(payload);
        MemberResponse updated = memberService.updateRemark(payload.memberId(), payload.remark());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("memberId", updated.id());
        result.put("remark", updated.remark());
        return JsonUtil.toJson(result);
    }
}
