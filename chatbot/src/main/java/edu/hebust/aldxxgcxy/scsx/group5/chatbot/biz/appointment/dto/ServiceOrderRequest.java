package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ServiceOrderRequest {

    @NotNull(message = "会员不能为空")
    private Long memberId;

    @NotBlank(message = "服务项目不能为空")
    @Size(max = 100, message = "服务项目不能超过 100 字")
    private String project;

    @NotBlank(message = "服务人不能为空")
    @Size(max = 50, message = "服务人不能超过 50 字")
    private String serverName;

    @NotBlank(message = "开始时间不能为空")
    private String startTime;

    @Size(max = 500, message = "耗材备注不能超过 500 字")
    private String materialNote;
}
