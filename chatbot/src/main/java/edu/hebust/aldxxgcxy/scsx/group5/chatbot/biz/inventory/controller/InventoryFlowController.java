package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.controller;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.dto.InventoryFlowRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.dto.InventoryFlowResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.service.InventoryFlowService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.CurrentUser;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.LoginUser;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.PageResult;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.R;
import jakarta.validation.Valid;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/inventory-flows")
@RequiredArgsConstructor
public class InventoryFlowController {

    private final InventoryFlowService flowService;

    @GetMapping
    public R<PageResult<InventoryFlowResponse>> list(
            @RequestParam(required = false) Long itemId,
            @RequestParam(required = false) String flowType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateStart,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateEnd,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size) {
        return R.ok(flowService.search(itemId, flowType, dateStart, dateEnd, page, size));
    }

    @PostMapping
    public ResponseEntity<R<InventoryFlowResponse>> create(
            @CurrentUser LoginUser user,
            @Valid @RequestBody InventoryFlowRequest request) {
        InventoryFlowResponse created = flowService.createFlow(request, user.userId());
        return ResponseEntity.status(HttpStatus.CREATED).body(R.ok(created));
    }
}
