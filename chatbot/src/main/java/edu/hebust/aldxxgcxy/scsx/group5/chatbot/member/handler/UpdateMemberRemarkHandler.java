package edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.handler;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.ActionHandler;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.PendingAction;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.MemberResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.payload.UpdateMemberRemarkPayload;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.service.MemberService;
import java.util.LinkedHashMap;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class UpdateMemberRemarkHandler implements ActionHandler {

    private final MemberService memberService;

    @Override
    public String actionType() {
        return "UPDATE_MEMBER_REMARK";
    }

    @Override
    public String execute(PendingAction action) {
        UpdateMemberRemarkPayload payload = JsonUtil.parse(action.getPayloadJson(), UpdateMemberRemarkPayload.class);
        if (payload == null || payload.getMemberId() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "待确认提案参数解析失败");
        }
        MemberResponse updated = memberService.updateRemark(payload.getMemberId(), payload.getRemark());
        LinkedHashMap<String, Object> result = new LinkedHashMap<>();
        result.put("memberId", updated.id());
        result.put("name", updated.name());
        result.put("remark", updated.remark() == null ? "" : updated.remark());
        return JsonUtil.toJson(result);
    }
}
