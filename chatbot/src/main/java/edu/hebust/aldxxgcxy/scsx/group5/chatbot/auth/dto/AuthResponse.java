package edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.dto.UserResponse;

import java.time.LocalDateTime;

public record AuthResponse(
        String token,
        String tokenType,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        LocalDateTime expiresAt,
        UserResponse user
) {
    public AuthResponse(String token, LocalDateTime expiresAt, UserResponse user) {
        this(token, "Bearer", expiresAt, user);
    }
}
