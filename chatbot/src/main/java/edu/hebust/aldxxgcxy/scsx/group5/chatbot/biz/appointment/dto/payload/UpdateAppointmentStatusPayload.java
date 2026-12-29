package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto.payload;

import lombok.Data;

@Data
public class UpdateAppointmentStatusPayload {

    private Long appointmentId;
    private String targetStatus;
}
