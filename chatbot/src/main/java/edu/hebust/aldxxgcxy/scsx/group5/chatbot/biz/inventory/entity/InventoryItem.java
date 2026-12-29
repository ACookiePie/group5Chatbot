package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("inventory_item")
public class InventoryItem {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private String spec;
    private String unit;
    private BigDecimal quantity;
    private BigDecimal safeStock;
    private String location;
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    @TableLogic
    private Integer deleted;
}
