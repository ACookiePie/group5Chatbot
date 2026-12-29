package edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "请输入用户名")
        @Pattern(regexp = "^[A-Za-z0-9_]{4,32}$", message = "用户名需为 4-32 位字母、数字或下划线")
        String username,

        @NotBlank(message = "请输入密码")
        @Size(min = 8, max = 64, message = "密码长度需为 8-64 位")
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "密码至少包含一个字母和一个数字")
        String password,

        @Size(min = 2, max = 30, message = "昵称长度需为 2-30 个字符")
        String nickname,

        @Pattern(regexp = "^$|^[0-9+\\- ]{6,20}$", message = "联系电话格式不正确")
        String phone
) {
}
