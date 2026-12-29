package edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.dto;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.entity.ChatSession;
import java.time.format.DateTimeFormatter;
import lombok.Data;

@Data
public class SessionResponse {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private Long id;
    private String title;
    private String model;
    private Integer pinned;
    private Integer archived;
    private String createTime;
    private String updateTime;

    public static SessionResponse from(ChatSession session) {
        SessionResponse dto = new SessionResponse();
        dto.setId(session.getId());
        dto.setTitle(session.getTitle());
        dto.setModel(session.getModel());
        dto.setPinned(session.getPinned());
        dto.setArchived(session.getArchived());
        dto.setCreateTime(session.getCreateTime() == null ? null : FMT.format(session.getCreateTime()));
        dto.setUpdateTime(session.getUpdateTime() == null ? null : FMT.format(session.getUpdateTime()));
        return dto;
    }
}
