package edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RenameSessionRequest {

    @NotBlank(message = "标题不能为空")
    @Size(max = 50, message = "标题长度不能超过 50 字")
    private String title;
}
