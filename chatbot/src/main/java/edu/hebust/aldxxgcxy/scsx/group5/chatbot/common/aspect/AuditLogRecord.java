package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.aspect;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("audit_log")
public class AuditLogRecord {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String username;
    private String module;
    private String action;
    private String method;
    private String path;
    private String paramsMasked;
    private String ip;
    private Integer success;
    private String errorMsg;
    private Long durationMs;
    private LocalDateTime createTime;
}