package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.announcement.tool;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface AnnouncementSearchMapper {

    @Select("<script>"
            + "select id, title, content, pinned, "
            + "date_format(start_time, '%Y-%m-%d %H:%i:%s') as startTime, "
            + "date_format(end_time, '%Y-%m-%d %H:%i:%s') as endTime "
            + "from announcement where deleted = 0 and status = 1 "
            + "and (start_time is null or start_time &lt;= now()) and (end_time is null or end_time &gt; now()) "
            + "<if test='keyword != null and keyword != \"\"'>"
            + "and (title like concat('%', #{keyword}, '%') or content like concat('%', #{keyword}, '%')) "
            + "</if>"
            + "order by pinned desc, id desc limit #{topK}"
            + "</script>")
    List<AnnouncementBrief> searchVisible(@Param("keyword") String keyword, @Param("topK") int topK);
}