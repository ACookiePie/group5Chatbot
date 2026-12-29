package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto.payload;

import lombok.Data;

@Data
public class CreateServiceOrderPayload {

    private Long memberId;
    private String memberName;
    private String project;
    private String serverName;
    private String startTime;
    private String materialNote;
}
