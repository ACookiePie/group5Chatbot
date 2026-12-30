package edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.dialog.dto;

import java.util.List;
import lombok.Data;

@Data
public class EditRequest {
    private Long messageId;
    private String content;
    private String model;
    private List<String> imageUrls;
}
