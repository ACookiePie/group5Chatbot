package edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.controller;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.dto.AuditLogResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.service.AdminAuditService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.PageResult;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.R;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/audit")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
public class AdminAuditController {

    private final AdminAuditService adminAuditService;

    @GetMapping
    public R<PageResult<AuditLogResponse>> list(
            @RequestParam(required = false) String module,
            @RequestParam(required = false) String username,
            @RequestParam(required = false) Integer success,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateStart,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateEnd,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size) {
        return R.ok(adminAuditService.search(module, username, success, dateStart, dateEnd, page, size));
    }
}
