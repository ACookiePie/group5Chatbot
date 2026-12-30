package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.handler;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.ActionHandler;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.PendingAction;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto.AppointmentRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto.AppointmentResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto.payload.CreateAppointmentPayload;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.service.AppointmentService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.aspect.AuditLog;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CreateAppointmentHandler implements ActionHandler {

    private final AppointmentService appointmentService;

    @Override
    public String actionType() {
        return "CREATE_APPOINTMENT";
    }

    @Override
    @AuditLog(module = "ASSISTANT", action = "EXECUTE")
    public String execute(PendingAction action) {
        CreateAppointmentPayload payload = JsonUtil.parse(action.getPayloadJson(), CreateAppointmentPayload.class);
        if (payload == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "待确认提案参数解析失败");
        }
        AppointmentRequest request = new AppointmentRequest();
        request.setMemberId(payload.getMemberId());
        request.setProject(payload.getProject());
        request.setAppointTime(payload.getAppointTime());
        request.setRemark(payload.getRemark());
        AppointmentResponse created = appointmentService.create(request, action.getUserId());
        return JsonUtil.toJson(Map.of(
                "appointmentId", created.getId(),
                "memberName", created.getMemberName(),
                "project", created.getProject(),
                "appointTime", created.getAppointTime(),
                "status", created.getStatus()));
    }
}
