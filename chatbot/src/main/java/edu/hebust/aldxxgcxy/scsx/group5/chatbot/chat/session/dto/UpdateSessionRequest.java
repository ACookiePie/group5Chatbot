package edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateSessionRequest {

    @Size(max = 50, message = "标题长度不能超过 50 字")
    private String title;

    private Integer pinned;

    private Integer archived;

    @Size(max = 100, message = "模型名不能超过 100 字")
    private String model;
}
