package edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.handler;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.ActionHandler;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.PendingAction;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.crypto.MaskUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.CreateMemberRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.MemberResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.payload.CreateMemberPayload;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.service.MemberService;
import java.util.LinkedHashMap;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CreateMemberHandler implements ActionHandler {

    private final MemberService memberService;

    @Override
    public String actionType() {
        return "CREATE_MEMBER";
    }

    @Override
    public String execute(PendingAction action) {
        CreateMemberPayload payload = JsonUtil.parse(action.getPayloadJson(), CreateMemberPayload.class);
        if (payload == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "待确认提案参数解析失败");
        }
        CreateMemberRequest request = new CreateMemberRequest(
                payload.getName(), payload.getPhone(), payload.getGender(), payload.getAge(),
                payload.getLevel(), payload.getTags(), payload.getRemark());
        MemberResponse created = memberService.create(request, action.getUserId());
        LinkedHashMap<String, Object> result = new LinkedHashMap<>();
        result.put("memberId", created.id());
        result.put("name", created.name());
        result.put("phoneMasked", MaskUtil.maskPhone(created.phone()));
        result.put("level", created.level());
        return JsonUtil.toJson(result);
    }
}
