package edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateMemberRequest(
        @NotBlank(message = "请输入会员姓名")
        @Size(min = 2, max = 50, message = "会员姓名长度需为 2-50 个字符")
        String name,

        @NotBlank(message = "请输入手机号")
        @Pattern(regexp = "^1[3-9]\\d{9}$", message = "请输入正确的 11 位手机号")
        String phone,

        @Size(max = 10, message = "性别字段过长")
        String gender,

        @Min(value = 0, message = "年龄不能小于 0")
        @Max(value = 150, message = "年龄不能大于 150")
        Integer age,

        @Size(max = 20, message = "会员等级最多 20 个字符")
        String level,

        @Size(max = 10, message = "标签最多选择 10 个")
        List<@NotBlank(message = "标签不能为空") @Size(max = 20, message = "单个标签最多 20 个字符") String> tags,

        @Size(max = 500, message = "备注最多 500 个字符")
        String remark
) {
    public CreateMemberRequest {
        name = normalize(name);
        phone = normalize(phone);
        gender = normalize(gender);
        level = normalize(level);
        remark = normalize(remark);
    }

    private static String normalize(String value) {
        return value == null ? null : value.trim();
    }
}
