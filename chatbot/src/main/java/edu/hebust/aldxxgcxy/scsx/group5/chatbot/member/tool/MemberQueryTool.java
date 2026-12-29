package edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.tool;

import java.util.List;

/**
 * Tool contract for the AI assistant module. Implementations enforce the current user's data scope.
 */
public interface MemberQueryTool {

    MemberAiSummary getCurrentMember();

    List<MemberAiSummary> searchMembers(String keyword, int limit);
}
