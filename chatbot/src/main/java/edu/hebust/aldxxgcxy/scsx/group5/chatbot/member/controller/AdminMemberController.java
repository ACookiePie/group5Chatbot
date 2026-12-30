package edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.controller;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.aspect.AuditLog;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.CurrentUser;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.LoginUser;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.PageResult;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.R;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.CreateMemberRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.MemberResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.UpdateMemberRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.service.MemberService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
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
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
public class AdminMemberController {

    private final MemberService memberService;

    @GetMapping
    public R<PageResult<MemberResponse>> search(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String gender,
            @RequestParam(required = false) String level,
            @RequestParam(defaultValue = "1") @Min(value = 1, message = "页码必须大于 0") long page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "每页条数必须大于 0")
            @Max(value = 100, message = "每页最多 100 条") long size
    ) {
        return R.ok(memberService.search(keyword, gender, level, page, size));
    }

    @GetMapping("/{id}")
    public R<MemberResponse> get(@PathVariable Long id) {
        return R.ok(memberService.getById(id));
    }

    @PostMapping
    @AuditLog(module = "MEMBER", action = "CREATE")
    public ResponseEntity<R<MemberResponse>> create(
            @CurrentUser LoginUser user,
            @Valid @RequestBody CreateMemberRequest request
    ) {
        MemberResponse created = memberService.create(request, user.userId());
        return ResponseEntity.status(HttpStatus.CREATED).body(R.ok(created));
    }

    @PutMapping("/{id}")
    @AuditLog(module = "MEMBER", action = "UPDATE")
    public R<MemberResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateMemberRequest request
    ) {
        return R.ok(memberService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @AuditLog(module = "MEMBER", action = "DELETE")
    public R<Void> delete(@PathVariable Long id) {
        memberService.delete(id);
        return R.ok();
    }
}
