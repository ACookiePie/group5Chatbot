package edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateRateLimitRequest(
        @NotNull(message = "限制次数不能为空")
        @Min(value = 0, message = "限制次数不能为负数")
        Integer limitCount,

        @NotNull(message = "窗口秒数不能为空")
        @Min(value = 1, message = "窗口秒数必须大于 0")
        @Max(value = 86400, message = "窗口秒数不能超过 86400")
        Integer windowSeconds,

        @NotNull(message = "启用状态不能为空")
        @Min(value = 0, message = "启用状态只能为 0 或 1")
        @Max(value = 1, message = "启用状态只能为 0 或 1")
        Integer enabled,

        @Size(max = 255, message = "说明不能超过 255 字")
        String description
) {
}
