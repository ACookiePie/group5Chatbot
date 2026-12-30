package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.handler;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.ActionHandler;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.PendingAction;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.dto.InventoryFlowRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.dto.InventoryFlowResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.dto.payload.InventoryFlowPayload;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.service.InventoryFlowService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.aspect.AuditLog;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class InventoryFlowHandler implements ActionHandler {

    private final InventoryFlowService flowService;

    @Override
    public String actionType() {
        return "INVENTORY_FLOW";
    }

    @Override
    @AuditLog(module = "ASSISTANT", action = "EXECUTE")
    public String execute(PendingAction action) {
        InventoryFlowPayload payload = JsonUtil.parse(action.getPayloadJson(), InventoryFlowPayload.class);
        if (payload == null || payload.itemId() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "待确认提案参数解析失败");
        }
        InventoryFlowResponse flow = flowService.createFlow(new InventoryFlowRequest(
                payload.itemId(), payload.flowType(), payload.quantity(), payload.remark()), action.getUserId());
        return JsonUtil.toJson(Map.of(
                "flowId", flow.id(),
                "itemId", flow.itemId(),
                "itemName", flow.itemName(),
                "flowType", flow.flowType(),
                "changeQty", flow.changeQty(),
                "beforeQty", flow.beforeQty(),
                "afterQty", flow.afterQty()));
    }
}
