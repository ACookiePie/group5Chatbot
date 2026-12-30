package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.handler;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.ActionHandler;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.PendingAction;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto.ServiceOrderRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto.ServiceOrderResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto.payload.CreateServiceOrderPayload;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.service.ServiceOrderService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.aspect.AuditLog;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CreateServiceOrderHandler implements ActionHandler {

    private final ServiceOrderService serviceOrderService;

    @Override
    public String actionType() {
        return "CREATE_SERVICE_ORDER";
    }

    @Override
    @AuditLog(module = "ASSISTANT", action = "EXECUTE")
    public String execute(PendingAction action) {
        CreateServiceOrderPayload payload = JsonUtil.parse(action.getPayloadJson(), CreateServiceOrderPayload.class);
        if (payload == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "待确认提案参数解析失败");
        }
        ServiceOrderRequest request = new ServiceOrderRequest();
        request.setMemberId(payload.getMemberId());
        request.setProject(payload.getProject());
        request.setServerName(payload.getServerName());
        request.setStartTime(payload.getStartTime());
        request.setMaterialNote(payload.getMaterialNote());
        ServiceOrderResponse created = serviceOrderService.create(request, action.getUserId());
        return JsonUtil.toJson(Map.of(
                "serviceOrderId", created.getId(),
                "memberName", created.getMemberName(),
                "project", created.getProject(),
                "serverName", created.getServerName(),
                "startTime", created.getStartTime(),
                "status", created.getStatus()));
    }
}
