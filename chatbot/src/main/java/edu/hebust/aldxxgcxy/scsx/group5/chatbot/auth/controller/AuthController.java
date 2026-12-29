package edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.controller;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.dto.AuthResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.dto.LoginRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.dto.RegisterRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.service.AuthService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.api.ApiResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.AuthContext;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AuthResponse>> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(authService.register(request)));
    }

    @PostMapping("/login")
    public ApiResponse<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok(authService.login(request));
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout() {
        authService.logout(AuthContext.current().userId());
        return ApiResponse.ok();
    }
}
