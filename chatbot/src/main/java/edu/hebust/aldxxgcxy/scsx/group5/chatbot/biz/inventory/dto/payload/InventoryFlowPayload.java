package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.dto.payload;

import java.math.BigDecimal;

public record InventoryFlowPayload(
        Long itemId,
        String itemName,
        String flowType,
        BigDecimal quantity,
        String remark
) {
}
