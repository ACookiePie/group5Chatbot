package edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.controller;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.dto.AdminStatsOverview;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.dto.AdminTrendPoint;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.service.AdminStatsService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.R;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/stats")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
public class AdminStatsController {

    private final AdminStatsService adminStatsService;

    @GetMapping("/overview")
    public R<AdminStatsOverview> overview() {
        return R.ok(adminStatsService.overview());
    }

    @GetMapping("/trend")
    public R<List<AdminTrendPoint>> trend(@RequestParam(required = false) Integer days) {
        return R.ok(adminStatsService.trend(days));
    }
}
