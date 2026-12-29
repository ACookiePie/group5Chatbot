package edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.payload;

import lombok.Data;

@Data
public class UpdateMemberRemarkPayload {

    private Long memberId;
    private String remark;
}
