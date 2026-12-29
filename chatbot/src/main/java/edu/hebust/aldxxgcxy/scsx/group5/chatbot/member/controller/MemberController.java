package edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.controller;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.api.ApiResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.AuthContext;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.MemberProfileResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.UpdateMyMemberRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.service.MemberService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/members/me")
public class MemberController {

    private final MemberService memberService;

    public MemberController(MemberService memberService) {
        this.memberService = memberService;
    }

    @GetMapping
    public ApiResponse<MemberProfileResponse> getMyProfile() {
        return ApiResponse.ok(memberService.getMyProfile(AuthContext.current().userId()));
    }

    @PutMapping
    public ApiResponse<MemberProfileResponse> updateMyProfile(@Valid @RequestBody UpdateMyMemberRequest request) {
        return ApiResponse.ok(memberService.updateMyProfile(AuthContext.current().userId(), request));
    }
}
