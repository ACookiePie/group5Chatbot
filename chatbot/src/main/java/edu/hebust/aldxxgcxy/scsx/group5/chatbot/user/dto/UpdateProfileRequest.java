package edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
        @Size(min = 2, max = 30, message = "昵称长度需为 2-30 个字符")
        String nickname,

        @Size(max = 255, message = "头像地址过长")
        @Pattern(regexp = "^(https?://\\S+|/(?!/)\\S*)?$", message = "头像地址格式不正确")
        String avatar,

        @Pattern(regexp = "^$|^[0-9+\\- ]{6,20}$", message = "联系电话格式不正确")
        String phone
) {
}
