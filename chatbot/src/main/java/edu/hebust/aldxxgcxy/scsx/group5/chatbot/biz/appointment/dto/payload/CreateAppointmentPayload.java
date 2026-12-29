package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto.payload;

import lombok.Data;

@Data
public class CreateAppointmentPayload {

    private Long memberId;
    private String memberName;
    private String project;
    private String appointTime;
    private String remark;
}
