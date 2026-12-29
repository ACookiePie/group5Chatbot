package edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.crypto.MaskUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.entity.MemberEntity;

public record MemberOptionResponse(
        Long id,
        String name,
        String phoneMasked,
        String level
) {
    public static MemberOptionResponse from(MemberEntity entity) {
        return new MemberOptionResponse(
                entity.getId(),
                entity.getName(),
                MaskUtil.maskPhone(entity.getPhone()),
                entity.getLevel()
        );
    }
}
