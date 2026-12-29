package edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record UpdateMemberRemarkPayload(
        @NotNull(message = "请选择要修改的会员")
        @Positive(message = "会员 ID 不正确")
        Long memberId,

        @NotNull(message = "请提供会员备注，清空时传空字符串")
        @Size(max = 500, message = "备注最多 500 个字符")
        String remark
) {
}
