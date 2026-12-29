package edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.controller;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.dto.AuthResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.dto.LoginRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.dto.RegisterRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.service.AuthService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.CurrentUser;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.LoginUser;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.R;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    public ResponseEntity<R<AuthResponse>> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(R.ok(authService.register(request)));
    }

    @PostMapping("/login")
    public R<AuthResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest servletRequest) {
        return R.ok(authService.login(request, clientIp(servletRequest)));
    }

    @PostMapping("/logout")
    public R<Void> logout(@CurrentUser LoginUser user) {
        authService.logout(user.userId());
        return R.ok();
    }

    private static String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
