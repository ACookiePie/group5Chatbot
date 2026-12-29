package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.mapper;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto.MemberBrief;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 预约/服务单模块只读查询会员档案（1 号负责写入），用于校验会员存在与回填会员姓名。
 */
@Mapper
public interface MemberLookupMapper {

    @Select("SELECT id, name FROM member WHERE id = #{id} AND deleted = 0")
    MemberBrief findById(@Param("id") Long id);

    @Select("SELECT id, name FROM member WHERE deleted = 0 AND name = #{name} LIMIT 2")
    List<MemberBrief> findByName(@Param("name") String name);

    @Select("SELECT id FROM member WHERE deleted = 0 AND name LIKE CONCAT('%', #{name}, '%')")
    List<Long> findIdsByNameLike(@Param("name") String name);

    @Select("<script>SELECT id, name FROM member WHERE deleted = 0 AND id IN "
            + "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    List<MemberBrief> findByIds(@Param("ids") List<Long> ids);
}
