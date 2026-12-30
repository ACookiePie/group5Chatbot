package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.handler;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.ActionHandler;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.PendingAction;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto.AppointmentResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto.payload.UpdateAppointmentStatusPayload;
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
public class UpdateAppointmentStatusHandler implements ActionHandler {

    private final AppointmentService appointmentService;

    @Override
    public String actionType() {
        return "UPDATE_APPOINTMENT_STATUS";
    }

    @Override
    @AuditLog(module = "ASSISTANT", action = "EXECUTE")
    public String execute(PendingAction action) {
        UpdateAppointmentStatusPayload payload =
                JsonUtil.parse(action.getPayloadJson(), UpdateAppointmentStatusPayload.class);
        if (payload == null || payload.getAppointmentId() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "待确认提案参数解析失败");
        }
        AppointmentResponse updated =
                appointmentService.updateStatus(payload.getAppointmentId(), payload.getTargetStatus());
        return JsonUtil.toJson(Map.of(
                "appointmentId", updated.getId(),
                "status", updated.getStatus()));
    }
}
