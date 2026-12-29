package edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.aspect.AuditLogRecord;
import java.time.LocalDateTime;

public record AuditLogResponse(
        Long id,
        Long userId,
        String username,
        String module,
        String action,
        String method,
        String path,
        String paramsMasked,
        String ip,
        Integer success,
        String errorMsg,
        Long durationMs,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        LocalDateTime createTime
) {
    public static AuditLogResponse from(AuditLogRecord record) {
        return new AuditLogResponse(
                record.getId(),
                record.getUserId(),
                record.getUsername(),
                record.getModule(),
                record.getAction(),
                record.getMethod(),
                record.getPath(),
                record.getParamsMasked(),
                record.getIp(),
                record.getSuccess(),
                record.getErrorMsg(),
                record.getDurationMs(),
                record.getCreateTime()
        );
    }
}
