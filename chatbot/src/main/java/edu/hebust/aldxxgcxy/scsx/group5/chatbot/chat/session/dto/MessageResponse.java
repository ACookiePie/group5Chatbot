package edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.dto;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.entity.ChatMessage;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import lombok.Data;
import tools.jackson.core.type.TypeReference;

@Data
public class MessageResponse {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final TypeReference<List<Map<String, Object>>> REF_LIST = new TypeReference<>() {
    };

    private Long id;
    private Long sessionId;
    private String role;
    private String content;
    private String model;
    private List<String> imageUrls;
    private Integer promptTokens;
    private Integer completionTokens;
    private String status;
    private String errorMsg;
    private List<Map<String, Object>> references;
    private Integer seq;
    private String createTime;
    private String updateTime;

    public static MessageResponse from(ChatMessage message) {
        MessageResponse dto = new MessageResponse();
        dto.setId(message.getId());
        dto.setSessionId(message.getSessionId());
        dto.setRole(message.getRole());
        dto.setContent(message.getContent());
        dto.setModel(message.getModel());
        dto.setImageUrls(parseImages(message.getImageUrls()));
        dto.setPromptTokens(message.getPromptTokens());
        dto.setCompletionTokens(message.getCompletionTokens());
        dto.setStatus(message.getStatus());
        dto.setErrorMsg(message.getErrorMsg());
        dto.setReferences(parseReferences(message.getReferencesJson()));
        dto.setSeq(message.getSeq());
        dto.setCreateTime(message.getCreateTime() == null ? null : FMT.format(message.getCreateTime()));
        dto.setUpdateTime(message.getUpdateTime() == null ? null : FMT.format(message.getUpdateTime()));
        return dto;
    }

    private static List<String> parseImages(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        String[] parsed = JsonUtil.parse(json, String[].class);
        return parsed == null ? List.of() : Arrays.asList(parsed);
    }

    private static List<Map<String, Object>> parseReferences(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        List<Map<String, Object>> parsed = JsonUtil.parseList(json, REF_LIST);
        return parsed == null ? List.of() : parsed;
    }
}
