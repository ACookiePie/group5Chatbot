package edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record UpdateUserRoleRequest(
        @NotBlank(message = "角色不能为空")
        @Pattern(regexp = "^(user|admin)$", message = "角色只能为 user 或 admin")
        String role
) {
}
