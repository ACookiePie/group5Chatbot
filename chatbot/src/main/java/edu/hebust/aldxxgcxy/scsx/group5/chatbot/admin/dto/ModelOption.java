package edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ModelOption(
        @NotBlank(message = "模型名不能为空")
        @Size(max = 100, message = "模型名不能超过 100 字")
        String name,

        @NotBlank(message = "模型显示名不能为空")
        @Size(max = 100, message = "模型显示名不能超过 100 字")
        String label,

        Boolean vision,

        Boolean tools
) {
}
