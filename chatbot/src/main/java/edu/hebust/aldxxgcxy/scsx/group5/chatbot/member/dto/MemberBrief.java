package edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.crypto.MaskUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.entity.MemberEntity;

public record MemberBrief(
        Long id,
        String name,
        String phoneMasked,
        String level
) {
    public static MemberBrief from(MemberEntity entity) {
        return new MemberBrief(
                entity.getId(),
                entity.getName(),
                MaskUtil.maskPhone(entity.getPhone()),
                entity.getLevel()
        );
    }
}
