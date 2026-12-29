package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AppointmentRequest {

    @NotNull(message = "会员不能为空")
    private Long memberId;

    @NotBlank(message = "预约项目不能为空")
    @Size(max = 100, message = "预约项目不能超过 100 字")
    private String project;

    @NotBlank(message = "预约时间不能为空")
    private String appointTime;

    @Size(max = 500, message = "备注不能超过 500 字")
    private String remark;
}
