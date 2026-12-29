package edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.entity.MemberEntity;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

public record MemberResponse(
        Long id,
        String name,
        String phone,
        String gender,
        Integer age,
        String level,
        List<String> tags,
        String remark,
        Long createBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        LocalDateTime createTime,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        LocalDateTime updateTime
) {
    public static MemberResponse from(MemberEntity entity) {
        return new MemberResponse(
                entity.getId(),
                entity.getName(),
                entity.getPhone(),
                entity.getGender(),
                entity.getAge(),
                entity.getLevel(),
                splitTags(entity.getTags()),
                entity.getRemark(),
                entity.getCreateBy(),
                entity.getCreateTime(),
                entity.getUpdateTime()
        );
    }

    public static List<String> splitTags(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(item -> !item.isEmpty())
                .toList();
    }
}
