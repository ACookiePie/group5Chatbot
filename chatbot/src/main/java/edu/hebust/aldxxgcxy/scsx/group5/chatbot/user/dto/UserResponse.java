package edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.dto;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.entity.UserEntity;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.enums.UserRole;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.enums.UserStatus;

import java.time.LocalDateTime;

public record UserResponse(
        Long id,
        String username,
        String nickname,
        String avatarUrl,
        UserRole role,
        UserStatus status,
        LocalDateTime lastLoginAt,
        LocalDateTime createdAt
) {
    public static UserResponse from(UserEntity user) {
        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getNickname(),
                user.getAvatarUrl(),
                user.getRole(),
                user.getStatus(),
                user.getLastLoginAt(),
                user.getCreatedAt()
        );
    }
}
