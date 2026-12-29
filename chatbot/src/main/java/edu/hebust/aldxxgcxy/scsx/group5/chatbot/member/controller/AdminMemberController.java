package edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.controller;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.api.ApiResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.api.PageResult;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.AuthContext;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.CreateMemberRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.MemberProfileResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.UpdateMemberRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.enums.ConstitutionType;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.enums.MemberStatus;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.service.MemberService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/admin/members")
public class AdminMemberController {

    private final MemberService memberService;

    public AdminMemberController(MemberService memberService) {
        this.memberService = memberService;
    }

    @GetMapping
    public ApiResponse<PageResult<MemberProfileResponse>> search(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) MemberStatus status,
            @RequestParam(required = false) ConstitutionType constitutionType,
            @RequestParam(defaultValue = "1") @Min(value = 1, message = "页码必须大于 0") long page,
            @RequestParam(defaultValue = "10") @Min(value = 1, message = "每页条数必须大于 0")
            @Max(value = 100, message = "每页最多 100 条") long size
    ) {
        return ApiResponse.ok(memberService.search(keyword, status, constitutionType, page, size));
    }

    @GetMapping("/{id}")
    public ApiResponse<MemberProfileResponse> get(@PathVariable Long id) {
        return ApiResponse.ok(memberService.getById(id));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<MemberProfileResponse>> create(@Valid @RequestBody CreateMemberRequest request) {
        MemberProfileResponse created = memberService.create(request, AuthContext.current().userId());
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(created));
    }

    @PutMapping("/{id}")
    public ApiResponse<MemberProfileResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateMemberRequest request
    ) {
        return ApiResponse.ok(memberService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        memberService.delete(id);
        return ApiResponse.ok();
    }
}
