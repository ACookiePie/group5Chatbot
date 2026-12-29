package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("inventory_flow")
public class InventoryFlow {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long itemId;
    private String itemName;
    private String flowType;
    private BigDecimal changeQty;
    private BigDecimal beforeQty;
    private BigDecimal afterQty;
    private String remark;
    private Long operatorId;
    private String operatorName;
    private LocalDateTime createTime;
}
