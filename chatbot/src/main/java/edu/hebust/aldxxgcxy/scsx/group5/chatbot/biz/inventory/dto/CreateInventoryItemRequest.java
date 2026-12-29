package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record CreateInventoryItemRequest(
        @NotBlank(message = "药材名不能为空")
        @Size(max = 100, message = "药材名不能超过 100 字")
        String name,

        @Size(max = 100, message = "规格不能超过 100 字")
        String spec,

        @Size(max = 20, message = "单位不能超过 20 字")
        String unit,

        @DecimalMin(value = "0", message = "初始数量不能为负数")
        @Digits(integer = 8, fraction = 2, message = "数量最多 8 位整数、2 位小数")
        BigDecimal quantity,

        @NotNull(message = "安全库存不能为空")
        @DecimalMin(value = "0", message = "安全库存不能为负数")
        @Digits(integer = 8, fraction = 2, message = "安全库存最多 8 位整数、2 位小数")
        BigDecimal safeStock,

        @Size(max = 50, message = "存放位置不能超过 50 字")
        String location,

        @Min(value = 0, message = "状态只能为 0 或 1")
        @Max(value = 1, message = "状态只能为 0 或 1")
        Integer status
) {
}
