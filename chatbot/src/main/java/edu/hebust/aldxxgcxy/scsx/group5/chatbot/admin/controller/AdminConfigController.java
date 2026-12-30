package edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.controller;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.dto.PlatformConfigResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.dto.UpdatePlatformConfigRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.service.AdminConfigService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.aspect.AuditLog;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.CurrentUser;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.LoginUser;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.R;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/config")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
public class AdminConfigController {

    private final AdminConfigService adminConfigService;

    @GetMapping
    public R<PlatformConfigResponse> get() {
        return R.ok(adminConfigService.get());
    }

    @PutMapping
    @AuditLog(module = "PLATFORM_CONFIG", action = "UPDATE")
    public R<PlatformConfigResponse> update(
            @CurrentUser LoginUser operator,
            @Valid @RequestBody UpdatePlatformConfigRequest request) {
        return R.ok(adminConfigService.update(request, operator.userId()));
    }

    @PostMapping("/models/fetch")
    public R<List<String>> fetchModels(@RequestBody Map<String, String> body) {
        return R.ok(adminConfigService.fetchModels(body.get("baseUrl"), body.get("apiKey")));
    }
}
