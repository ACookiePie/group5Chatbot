package edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.controller;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.service.AuthService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.api.ApiResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.AuthContext;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.dto.ChangePasswordRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.dto.UpdateProfileRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.dto.UserResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/user")
public class UserController {

    private final AuthService authService;

    public UserController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/me")
    public ApiResponse<UserResponse> me() {
        return ApiResponse.ok(authService.me(AuthContext.current().userId()));
    }

    @PutMapping("/profile")
    public ApiResponse<UserResponse> updateProfile(@Valid @RequestBody UpdateProfileRequest request) {
        return ApiResponse.ok(authService.updateProfile(AuthContext.current().userId(), request));
    }

    @PutMapping("/password")
    public ApiResponse<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(AuthContext.current().userId(), request);
        return ApiResponse.ok();
    }
}
