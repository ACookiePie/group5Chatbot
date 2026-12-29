package edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("chat_message")
public class ChatMessage {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long sessionId;
    private Long userId;
    private String role;
    private String content;
    private String model;
    private String imageUrls;
    private Integer promptTokens;
    private Integer completionTokens;
    private String status;
    private String errorMsg;
    private String referencesJson;
    private Integer seq;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
