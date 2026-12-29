package edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("member")
public class MemberEntity {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private String phone;
    private String gender;
    private Integer age;
    private String level;
    private String tags;
    private String remark;
    private Long createBy;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    @TableLogic
    private Integer deleted;
}
