package edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.dto;

public record ResetPasswordResponse(
        Long userId,
        String username,
        String password,
        boolean generated
) {
}
