package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.entity.InventoryItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface InventoryItemMapper extends BaseMapper<InventoryItem> {

    @Select("SELECT * FROM inventory_item WHERE id = #{id} AND deleted = 0 FOR UPDATE")
    InventoryItem lockById(@Param("id") Long id);

    @Select("SELECT COUNT(*) FROM inventory_item WHERE name = #{name} AND spec = #{spec}")
    int countByNameAndSpec(@Param("name") String name, @Param("spec") String spec);

    @Select("SELECT COUNT(*) FROM inventory_item WHERE name = #{name} AND spec = #{spec} AND id <> #{id}")
    int countByNameAndSpecExcludingId(
            @Param("name") String name,
            @Param("spec") String spec,
            @Param("id") Long id
    );

    @Select("SELECT COUNT(*) FROM inventory_item WHERE deleted = 0 AND quantity <= safe_stock")
    long countLowStock();
}
