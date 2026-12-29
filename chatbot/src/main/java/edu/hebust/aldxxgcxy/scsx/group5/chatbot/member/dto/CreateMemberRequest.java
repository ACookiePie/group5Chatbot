package edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.enums.ConstitutionType;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.enums.Gender;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.enums.MemberStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public record CreateMemberRequest(
        Long userId,

        @NotBlank(message = "请输入会员姓名或显示名称")
        @Size(min = 2, max = 30, message = "显示名称长度需为 2-30 个字符")
        String displayName,

        Gender gender,

        @Pattern(regexp = "^$|^[0-9+\\- ]{6,20}$", message = "联系电话格式不正确")
        String phone,

        @PastOrPresent(message = "出生日期不能晚于今天")
        LocalDate birthDate,

        ConstitutionType constitutionType,

        @Size(max = 8, message = "调养关注最多选择 8 项")
        List<@NotBlank(message = "关注项不能为空") @Size(max = 20, message = "单个关注项最多 20 个字符") String> focusAreas,

        @Size(max = 500, message = "备注最多 500 个字符")
        String remark,

        MemberStatus status
) {
}
