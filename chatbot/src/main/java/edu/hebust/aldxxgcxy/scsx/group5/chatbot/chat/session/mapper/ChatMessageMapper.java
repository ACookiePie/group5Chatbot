package edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.entity.ChatMessage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface ChatMessageMapper extends BaseMapper<ChatMessage> {

    @Select("SELECT COALESCE(MAX(seq), 0) + 1 FROM chat_message WHERE session_id = #{sessionId}")
    int nextSeq(@Param("sessionId") Long sessionId);
}
