package edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.controller;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.service.AuthService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.CurrentUser;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.LoginUser;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.R;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.dto.ChangePasswordRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.dto.UpdateProfileRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.dto.UserResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {

    private final AuthService authService;

    @GetMapping("/me")
    public R<UserResponse> me(@CurrentUser LoginUser user) {
        return R.ok(authService.me(user.userId()));
    }

    @PutMapping("/profile")
    public R<UserResponse> updateProfile(
            @CurrentUser LoginUser user,
            @Valid @RequestBody UpdateProfileRequest request
    ) {
        return R.ok(authService.updateProfile(user.userId(), request));
    }

    @PutMapping("/password")
    public R<Void> changePassword(
            @CurrentUser LoginUser user,
            @Valid @RequestBody ChangePasswordRequest request
    ) {
        authService.changePassword(user.userId(), request);
        return R.ok();
    }
}
