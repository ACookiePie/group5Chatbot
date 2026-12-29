package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.entity.InventoryItem;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record InventoryItemResponse(
        Long id,
        String name,
        String spec,
        String unit,
        BigDecimal quantity,
        BigDecimal safeStock,
        String location,
        Integer status,
        boolean lowStock,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        LocalDateTime createTime,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        LocalDateTime updateTime
) {
    public static InventoryItemResponse from(InventoryItem item) {
        boolean low = item.getQuantity() != null && item.getSafeStock() != null
                && item.getQuantity().compareTo(item.getSafeStock()) <= 0;
        return new InventoryItemResponse(
                item.getId(),
                item.getName(),
                item.getSpec(),
                item.getUnit(),
                item.getQuantity(),
                item.getSafeStock(),
                item.getLocation(),
                item.getStatus(),
                low,
                item.getCreateTime(),
                item.getUpdateTime()
        );
    }
}
