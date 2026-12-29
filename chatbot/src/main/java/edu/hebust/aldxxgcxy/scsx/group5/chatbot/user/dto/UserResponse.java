package edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.entity.UserEntity;

import java.time.LocalDateTime;

public record UserResponse(
        Long id,
        String username,
        String nickname,
        String avatar,
        String phone,
        String role,
        Integer status,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        LocalDateTime lastLoginTime,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        LocalDateTime createTime
) {
    public static UserResponse from(UserEntity user) {
        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getNickname(),
                user.getAvatar(),
                user.getPhone(),
                user.getRole(),
                user.getStatus(),
                user.getLastLoginTime(),
                user.getCreateTime()
        );
    }
}
