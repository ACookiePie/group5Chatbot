package edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.enums.ConstitutionType;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.enums.Gender;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.enums.MemberStatus;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("member_profile")
public class MemberProfileEntity {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String memberNo;
    private String displayName;
    private Gender gender;
    private String phone;
    private LocalDate birthDate;
    private ConstitutionType constitutionType;
    private String focusAreas;
    private String remark;
    private MemberStatus status;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @TableLogic
    private Integer deleted;
}
