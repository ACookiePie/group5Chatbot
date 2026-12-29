package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record InventoryFlowRequest(
        @NotNull(message = "库存条目不能为空")
        Long itemId,

        @NotBlank(message = "流水类型不能为空")
        String flowType,

        @NotNull(message = "数量不能为空")
        @Digits(integer = 8, fraction = 2, message = "数量最多 8 位整数、2 位小数")
        BigDecimal quantity,

        @Size(max = 255, message = "备注不能超过 255 字")
        String remark
) {
}
