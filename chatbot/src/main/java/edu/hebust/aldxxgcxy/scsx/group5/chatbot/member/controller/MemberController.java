package edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.controller;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.R;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.MemberOptionResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.service.MemberService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 登录用户可用的会员只读选项接口，供预约 / 服务单等业务表单选择会员；不返回手机号明文、备注等敏感字段。
 */
@Validated
@RestController
@RequestMapping("/api/members")
@RequiredArgsConstructor
public class MemberController {

    private final MemberService memberService;

    @GetMapping("/options")
    public R<List<MemberOptionResponse>> options(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "返回条数必须大于 0")
            @Max(value = 50, message = "最多返回 50 条") long limit
    ) {
        return R.ok(memberService.searchOptions(keyword, limit));
    }
}
