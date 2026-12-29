package edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("sys_user")
public class UserEntity {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String username;
    private String password;
    private String nickname;
    private String avatar;
    private String phone;
    private String role;
    private Integer status;
    private Integer pwdVersion;
    private LocalDateTime lastLoginTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    @TableLogic
    private Integer deleted;

    public void setStatus(Integer status) {
        // Disabling an account invalidates every token issued before the disable.
        if (this.status != null && this.status == 1 && status != null && status != 1
                && this.pwdVersion != null) {
            this.pwdVersion = this.pwdVersion + 1;
        }
        this.status = status;
    }
}
