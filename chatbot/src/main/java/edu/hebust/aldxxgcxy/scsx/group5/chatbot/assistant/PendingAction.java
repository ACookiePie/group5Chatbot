package edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("pending_action")
public class PendingAction {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Long sessionId;
    private Long messageId;
    private String toolName;
    private String actionType;
    private String title;
    private String payloadJson;
    private String previewJson;
    private String status;
    private String idempotencyKey;
    private LocalDateTime expireAt;
    private LocalDateTime executedAt;
    private String resultJson;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}