package edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.dto;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.dto.UserResponse;

import java.time.Instant;

public record AuthResponse(
        String token,
        String tokenType,
        Instant expiresAt,
        UserResponse user
) {
    public AuthResponse(String token, Instant expiresAt, UserResponse user) {
        this(token, "Bearer", expiresAt, user);
    }
}
