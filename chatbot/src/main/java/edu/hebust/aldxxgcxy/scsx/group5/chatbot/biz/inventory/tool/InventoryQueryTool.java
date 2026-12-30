package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.tool;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.AiTool;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.PendingAction;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.PendingActionService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.ToolRegistry;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.dto.InventoryFlowResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.dto.InventoryItemResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.dto.payload.InventoryFlowPayload;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.entity.InventoryItem;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.service.InventoryFlowService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.service.InventoryService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.support.QuantityUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.PageResult;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

@AiTool
@RequiredArgsConstructor
public class InventoryQueryTool {

    private final InventoryService inventoryService;
    private final InventoryFlowService flowService;
    private final PendingActionService pendingActionService;

    @Tool(name = "queryInventory",
            description = "查询门店库存，只读不写库。可按药材名称关键字 name（匹配药材名或规格）和 lowStockOnly"
                    + "（true 只返回当前数量小于等于安全库存的条目）筛选，最多返回 20 条。"
                    + "返回条目 id、药材名、规格、单位、当前数量、安全库存、是否低库存、存放位置、状态。")
    public String queryInventory(
            @ToolParam(description = "药材名关键字，可为空") String name,
            @ToolParam(description = "是否只查低库存，true/false，可为空") Boolean lowStockOnly) {
        PageResult<InventoryItemResponse> page = inventoryService.search(name, null, lowStockOnly, 1, 20);
        List<Map<String, Object>> items = new ArrayList<>();
        for (InventoryItemResponse item : page.getList()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", item.id());
            row.put("name", item.name());
            row.put("spec", item.spec());
            row.put("unit", item.unit());
            row.put("quantity", item.quantity());
            row.put("safeStock", item.safeStock());
            row.put("lowStock", item.lowStock());
            row.put("location", item.location());
            row.put("status", item.status());
            items.add(row);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("rows", items.size());
        result.put("items", items);
        result.put("note", items.isEmpty()
                ? "未查到符合条件的库存条目，请如实告知用户，不要编造数据。"
                : "以上为只读库存查询结果，请按返回内容如实回答。");
        return JsonUtil.toJson(result);
    }

    @Tool(name = "proposeInventoryFlow",
            description = "生成库存出入库流水的待确认提案，不直接写库，需用户确认后才生效。"
                    + "可通过 itemId 指定条目，或提供 itemName（可再提供 spec 消除同名歧义）；"
                    + "flowType 取 IN（入库）、OUT（出库）或 ADJUST（盘点调整）；"
                    + "IN/OUT 的 quantity 必须大于 0，ADJUST 的 quantity 为带符号的调整差值（不能为 0）；"
                    + "remark 可为空。返回 actionId 与状态 PROPOSED。")
    public String proposeInventoryFlow(
            @ToolParam(description = "库存条目 id，可为空；与 itemName 二选一") Long itemId,
            @ToolParam(description = "药材名称，可为空；itemId 为空时必填") String itemName,
            @ToolParam(description = "规格，可为空；同名药材时用于区分") String spec,
            @ToolParam(description = "流水类型 IN/OUT/ADJUST") String flowType,
            @ToolParam(description = "数量：IN/OUT 填正数，ADJUST 填带符号差值") BigDecimal quantity,
            @ToolParam(description = "备注，可为空") String remark,
            ToolContext toolContext) {
        Long userId = requireUserId(toolContext);
        InventoryItem item = inventoryService.resolveItem(itemId, itemName, spec);
        if (item.getStatus() == null || item.getStatus() != 1) {
            throw new BizException(ErrorCode.STATE_ERROR, "库存条目已停用，不能新增流水");
        }
        String type = InventoryFlowService.normalizeFlowType(flowType);
        BigDecimal normalizedQty = InventoryFlowService.normalizeQuantity(type, quantity);
        BigDecimal delta = InventoryFlowService.deltaFor(type, normalizedQty);
        BigDecimal before = QuantityUtil.normalizeNullableNonNegative(item.getQuantity(), "当前库存");
        BigDecimal after = before.add(delta);
        if (after.signum() < 0) {
            throw new BizException(ErrorCode.STATE_ERROR,
                    InventoryFlowService.TYPE_OUT.equals(type) ? "出库数量不能大于当前库存" : "调整后库存不能小于 0");
        }
        if (after.compareTo(QuantityUtil.MAX) > 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "入库后库存超出可记录范围");
        }
        String remarkText = remark == null ? "" : remark.trim();
        if (remarkText.length() > 255) {
            throw new BizException(ErrorCode.BAD_REQUEST, "备注不能超过 255 字");
        }

        InventoryFlowPayload payload = new InventoryFlowPayload(
                item.getId(), item.getName(), type, normalizedQty, remarkText);
        List<Map<String, String>> preview = new ArrayList<>();
        preview.add(field("药材", item.getName() + (item.getSpec() == null || item.getSpec().isBlank() ? "" : " / " + item.getSpec())));
        preview.add(field("流水类型", flowTypeLabel(type)));
        preview.add(field("当前数量", before.stripTrailingZeros().toPlainString() + " " + item.getUnit()));
        preview.add(field("变更数量", (delta.signum() > 0 ? "+" : "") + delta.stripTrailingZeros().toPlainString()
                + " " + item.getUnit()));
        preview.add(field("变更后数量", after.stripTrailingZeros().toPlainString() + " " + item.getUnit()));
        preview.add(field("备注", remarkText.isEmpty() ? "无" : remarkText));

        PendingAction action = pendingActionService.propose(new PendingActionService.ProposeCommand(
                userId,
                longValue(toolContext, ToolRegistry.CTX_SESSION_ID),
                longValue(toolContext, ToolRegistry.CTX_MESSAGE_ID),
                "proposeInventoryFlow",
                "INVENTORY_FLOW",
                "库存出入库",
                JsonUtil.toJson(payload),
                JsonUtil.toJson(preview)));
        return JsonUtil.toJson(Map.of("actionId", action.getId(), "status", action.getStatus()));
    }

    private static String flowTypeLabel(String type) {
        return switch (type) {
            case InventoryFlowService.TYPE_IN -> "入库";
            case InventoryFlowService.TYPE_OUT -> "出库";
            default -> "盘点调整";
        };
    }

    private static Map<String, String> field(String label, String value) {
        Map<String, String> item = new LinkedHashMap<>();
        item.put("label", label);
        item.put("value", value);
        return item;
    }

    private static Long requireUserId(ToolContext toolContext) {
        Long userId = longValue(toolContext, ToolRegistry.CTX_USER_ID);
        if (userId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, PendingActionService.MSG_MISSING_CONTEXT);
        }
        return userId;
    }

    private static Long longValue(ToolContext toolContext, String key) {
        if (toolContext == null || toolContext.getContext() == null) {
            return null;
        }
        Object value = toolContext.getContext().get(key);
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            try {
                return Long.parseLong(text.trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }
}
