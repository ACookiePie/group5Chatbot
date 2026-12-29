package edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.dto.AuditLogResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.aspect.AuditLogRecord;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.aspect.AuditLogRecordMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.PageResult;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AdminAuditService {

    private static final int MAX_PAGE_SIZE = 100;

    private final AuditLogRecordMapper auditMapper;

    public PageResult<AuditLogResponse> search(String module, String username, Integer success,
                                               LocalDate dateStart, LocalDate dateEnd,
                                               long page, long size) {
        long p = page < 1 ? 1 : page;
        long s = Math.min(Math.max(size < 1 ? 20 : size, 1), MAX_PAGE_SIZE);
        if (success != null && success != 0 && success != 1) {
            throw new BizException(ErrorCode.BAD_REQUEST, "结果只能为 0 或 1");
        }
        if (dateStart != null && dateEnd != null && dateStart.isAfter(dateEnd)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "开始日期不能晚于结束日期");
        }
        LambdaQueryWrapper<AuditLogRecord> wrapper = new LambdaQueryWrapper<>();
        if (module != null && !module.isBlank()) {
            wrapper.eq(AuditLogRecord::getModule, module.trim().toUpperCase());
        }
        if (username != null && !username.isBlank()) {
            wrapper.like(AuditLogRecord::getUsername, escapeLike(username.trim()));
        }
        if (success != null) {
            wrapper.eq(AuditLogRecord::getSuccess, success);
        }
        if (dateStart != null) {
            wrapper.ge(AuditLogRecord::getCreateTime, dateStart.atStartOfDay());
        }
        if (dateEnd != null) {
            wrapper.lt(AuditLogRecord::getCreateTime, dateEnd.plusDays(1).atStartOfDay());
        }
        wrapper.orderByDesc(AuditLogRecord::getCreateTime).orderByDesc(AuditLogRecord::getId);
        IPage<AuditLogRecord> result = auditMapper.selectPage(new Page<>(p, s), wrapper);
        List<AuditLogResponse> list = result.getRecords().stream()
                .map(AuditLogResponse::from)
                .toList();
        return PageResult.of(list, result.getTotal(), p, s);
    }

    private static String escapeLike(String keyword) {
        return keyword.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
