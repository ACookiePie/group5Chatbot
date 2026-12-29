package edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank(message = "请输入用户名")
        @Size(max = 32, message = "用户名格式不正确")
        String username,

        @NotBlank(message = "请输入密码")
        @Size(max = 64, message = "密码格式不正确")
        String password
) {
}
