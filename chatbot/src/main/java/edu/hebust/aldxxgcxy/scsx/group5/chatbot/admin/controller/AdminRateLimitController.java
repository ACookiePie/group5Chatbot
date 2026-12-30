package edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.controller;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.dto.RateLimitRuleResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.dto.UpdateRateLimitRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.service.AdminRateLimitService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.aspect.AuditLog;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.R;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/rate-limits")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
public class AdminRateLimitController {

    private final AdminRateLimitService adminRateLimitService;

    @GetMapping
    public R<List<RateLimitRuleResponse>> list() {
        return R.ok(adminRateLimitService.list());
    }

    @PutMapping("/{dimension}")
    @AuditLog(module = "RATE_LIMIT", action = "UPDATE")
    public R<RateLimitRuleResponse> update(
            @PathVariable String dimension,
            @Valid @RequestBody UpdateRateLimitRequest request) {
        return R.ok(adminRateLimitService.update(dimension, request));
    }
}
