package edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.entity.MemberProfileEntity;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.enums.ConstitutionType;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.enums.Gender;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.enums.MemberStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

public record MemberProfileResponse(
        Long id,
        Long userId,
        String memberNo,
        String displayName,
        Gender gender,
        String phone,
        LocalDate birthDate,
        ConstitutionType constitutionType,
        List<String> focusAreas,
        String remark,
        MemberStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static MemberProfileResponse from(MemberProfileEntity entity) {
        return new MemberProfileResponse(
                entity.getId(),
                entity.getUserId(),
                entity.getMemberNo(),
                entity.getDisplayName(),
                entity.getGender(),
                entity.getPhone(),
                entity.getBirthDate(),
                entity.getConstitutionType(),
                splitFocusAreas(entity.getFocusAreas()),
                entity.getRemark(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }

    public static List<String> splitFocusAreas(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(item -> !item.isEmpty())
                .toList();
    }
}
