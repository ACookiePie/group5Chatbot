package edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("tool_call_log")
public class ToolCallLog {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Long sessionId;
    private Long messageId;
    private String toolName;
    private String argsMasked;
    private String resultSummary;
    private Integer success;
    private String errorMsg;
    private Long durationMs;
    private LocalDateTime createTime;
}