package edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.tool;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.MemberProfileResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.entity.MemberProfileEntity;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.enums.ConstitutionType;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.enums.Gender;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.enums.MemberStatus;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Minimal member view exposed to the AI assistant. Contact details and remarks are intentionally omitted.
 */
public record MemberAiSummary(
        String memberNo,
        String displayName,
        Gender gender,
        ConstitutionType constitutionType,
        List<String> focusAreas,
        MemberStatus status,
        LocalDateTime updatedAt
) {
    public static MemberAiSummary from(MemberProfileEntity entity) {
        return new MemberAiSummary(
                entity.getMemberNo(),
                entity.getDisplayName(),
                entity.getGender(),
                entity.getConstitutionType(),
                MemberProfileResponse.splitFocusAreas(entity.getFocusAreas()),
                entity.getStatus(),
                entity.getUpdatedAt()
        );
    }
}
