package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.entity.ServiceOrder;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.support.TimeSupport;
import lombok.Data;

@Data
public class ServiceOrderResponse {

    private Long id;
    private Long memberId;
    private String memberName;
    private String project;
    private String serverName;
    private String startTime;
    private String status;
    private String materialNote;
    private Long createdBy;
    private String createTime;
    private String updateTime;

    public static ServiceOrderResponse from(ServiceOrder order, String memberName) {
        ServiceOrderResponse dto = new ServiceOrderResponse();
        dto.setId(order.getId());
        dto.setMemberId(order.getMemberId());
        dto.setMemberName(memberName == null ? "" : memberName);
        dto.setProject(order.getProject());
        dto.setServerName(order.getServerName());
        dto.setStartTime(TimeSupport.formatDateTime(order.getStartTime()));
        dto.setStatus(order.getStatus());
        dto.setMaterialNote(order.getMaterialNote());
        dto.setCreatedBy(order.getCreatedBy());
        dto.setCreateTime(TimeSupport.formatDateTime(order.getCreateTime()));
        dto.setUpdateTime(TimeSupport.formatDateTime(order.getUpdateTime()));
        return dto;
    }
}
