package edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.tool;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BusinessException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.AuthContext;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.service.MemberService;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class DefaultMemberQueryTool implements MemberQueryTool {

    private final MemberService memberService;

    public DefaultMemberQueryTool(MemberService memberService) {
        this.memberService = memberService;
    }

    @Override
    public MemberAiSummary getCurrentMember() {
        return memberService.getCurrentSummary(AuthContext.current().userId());
    }

    @Override
    public List<MemberAiSummary> searchMembers(String keyword, int limit) {
        if (!AuthContext.isAdmin()) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return memberService.searchActiveForAi(keyword, limit);
    }
}
