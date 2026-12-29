package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.entity.InventoryFlow;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record InventoryFlowResponse(
        Long id,
        Long itemId,
        String itemName,
        String flowType,
        BigDecimal changeQty,
        BigDecimal beforeQty,
        BigDecimal afterQty,
        String remark,
        Long operatorId,
        String operatorName,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        LocalDateTime createTime
) {
    public static InventoryFlowResponse from(InventoryFlow flow) {
        return new InventoryFlowResponse(
                flow.getId(),
                flow.getItemId(),
                flow.getItemName(),
                flow.getFlowType(),
                flow.getChangeQty(),
                flow.getBeforeQty(),
                flow.getAfterQty(),
                flow.getRemark(),
                flow.getOperatorId(),
                flow.getOperatorName(),
                flow.getCreateTime()
        );
    }
}
