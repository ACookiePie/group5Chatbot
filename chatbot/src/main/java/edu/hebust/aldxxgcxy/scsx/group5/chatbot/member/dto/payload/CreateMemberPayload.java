package edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.payload;

import java.util.List;
import lombok.Data;

@Data
public class CreateMemberPayload {

    private String name;
    private String phone;
    private String gender;
    private Integer age;
    private String level;
    private List<String> tags;
    private String remark;
}
