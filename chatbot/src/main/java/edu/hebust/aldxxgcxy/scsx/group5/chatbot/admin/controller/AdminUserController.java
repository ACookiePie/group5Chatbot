package edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.controller;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.dto.AdminUserResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.dto.ResetPasswordRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.dto.ResetPasswordResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.dto.UpdateUserRoleRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.dto.UpdateUserStatusRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.service.AdminUserService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.aspect.AuditLog;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.CurrentUser;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.LoginUser;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.PageResult;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.R;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
public class AdminUserController {

    private final AdminUserService adminUserService;

    @GetMapping
    public R<PageResult<AdminUserResponse>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String role,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size) {
        return R.ok(adminUserService.search(keyword, status, role, page, size));
    }

    @GetMapping("/{id}")
    public R<AdminUserResponse> get(@PathVariable Long id) {
        return R.ok(adminUserService.get(id));
    }

    @PutMapping("/{id}/status")
    @AuditLog(module = "ADMIN_USER", action = "UPDATE_STATUS")
    public R<AdminUserResponse> updateStatus(
            @CurrentUser LoginUser operator,
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserStatusRequest request) {
        return R.ok(adminUserService.updateStatus(id, request.status(), operator.userId()));
    }

    @PutMapping("/{id}/password")
    @AuditLog(module = "ADMIN_USER", action = "RESET_PASSWORD")
    public R<ResetPasswordResponse> resetPassword(
            @PathVariable Long id,
            @RequestBody(required = false) ResetPasswordRequest request) {
        String requested = request == null ? null : request.password();
        return R.ok(adminUserService.resetPassword(id, requested));
    }

    @PutMapping("/{id}/role")
    @AuditLog(module = "ADMIN_USER", action = "UPDATE_ROLE")
    public R<AdminUserResponse> updateRole(
            @CurrentUser LoginUser operator,
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserRoleRequest request) {
        return R.ok(adminUserService.updateRole(id, request.role(), operator.userId()));
    }
}
