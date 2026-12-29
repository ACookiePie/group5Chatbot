package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.controller;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.dto.CreateInventoryItemRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.dto.InventoryItemResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.dto.UpdateInventoryItemRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.service.InventoryService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.CurrentUser;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.LoginUser;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.PageResult;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.R;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/inventory")
@RequiredArgsConstructor
public class InventoryController {

    private final InventoryService inventoryService;

    @GetMapping
    public R<PageResult<InventoryItemResponse>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) Boolean lowStockOnly,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size) {
        return R.ok(inventoryService.search(keyword, status, lowStockOnly, page, size));
    }

    @GetMapping("/{id}")
    public R<InventoryItemResponse> get(@PathVariable Long id) {
        return R.ok(inventoryService.get(id));
    }

    @PostMapping
    public ResponseEntity<R<InventoryItemResponse>> create(
            @CurrentUser LoginUser user,
            @Valid @RequestBody CreateInventoryItemRequest request) {
        InventoryItemResponse created = inventoryService.create(request, user.userId());
        return ResponseEntity.status(HttpStatus.CREATED).body(R.ok(created));
    }

    @PutMapping("/{id}")
    public R<InventoryItemResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateInventoryItemRequest request) {
        return R.ok(inventoryService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        inventoryService.delete(id);
        return R.ok();
    }
}
