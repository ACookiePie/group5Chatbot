package edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.action;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.ActionHandler;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.PendingAction;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.aspect.AuditLog;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.CreateMemberRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.MemberResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.service.MemberService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.support.MemberAiAccessGuard;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.support.MemberRequestValidator;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CreateMemberActionHandler implements ActionHandler {

    private final MemberService memberService;
    private final MemberAiAccessGuard accessGuard;
    private final MemberRequestValidator requestValidator;

    @Override
    public String actionType() {
        return MemberActionTypes.CREATE_MEMBER;
    }

    @Override
    @AuditLog(module = "ASSISTANT", action = "EXECUTE")
    public String execute(PendingAction action) {
        accessGuard.requireAdmin(action.getUserId(), "仅管理员可执行新增会员操作");
        CreateMemberRequest request = JsonUtil.parse(action.getPayloadJson(), CreateMemberRequest.class);
        if (request == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "待确认的新增会员参数无效");
        }
        requestValidator.validate(request);
        MemberResponse created = memberService.create(request, action.getUserId());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("memberId", created.id());
        result.put("name", created.name());
        return JsonUtil.toJson(result);
    }
}
