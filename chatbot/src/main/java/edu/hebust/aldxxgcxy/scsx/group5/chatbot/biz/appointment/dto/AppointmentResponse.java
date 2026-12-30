package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.entity.Appointment;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.support.TimeSupport;
import lombok.Data;

@Data
public class AppointmentResponse {

    private Long id;
    private Long memberId;
    private String memberName;
    private String project;
    private String appointTime;
    private String status;
    private String remark;
    private Long createdBy;
    private String createTime;
    private String updateTime;

    public static AppointmentResponse from(Appointment appointment, String memberName) {
        AppointmentResponse dto = new AppointmentResponse();
        dto.setId(appointment.getId());
        dto.setMemberId(appointment.getMemberId());
        dto.setMemberName(memberName == null ? "" : memberName);
        dto.setProject(appointment.getProject());
        dto.setAppointTime(TimeSupport.formatDateTime(appointment.getAppointTime()));
        dto.setStatus(appointment.getStatus());
        dto.setRemark(appointment.getRemark());
        dto.setCreatedBy(appointment.getCreatedBy());
        dto.setCreateTime(TimeSupport.formatDateTime(appointment.getCreateTime()));
        dto.setUpdateTime(TimeSupport.formatDateTime(appointment.getUpdateTime()));
        return dto;
    }
}
