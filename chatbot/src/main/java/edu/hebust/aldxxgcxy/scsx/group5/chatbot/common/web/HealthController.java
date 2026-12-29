package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {

    @GetMapping("/api/health")
    public R<String> health() {
        return R.ok("up");
    }
}