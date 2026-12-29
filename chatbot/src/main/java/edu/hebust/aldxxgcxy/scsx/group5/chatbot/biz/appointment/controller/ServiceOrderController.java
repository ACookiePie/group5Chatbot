package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.controller;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto.ServiceOrderRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto.ServiceOrderResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto.StatusRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.service.ServiceOrderService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.CurrentUser;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.LoginUser;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.PageResult;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.R;
import jakarta.validation.Valid;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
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
@RequestMapping("/api/service-orders")
@RequiredArgsConstructor
public class ServiceOrderController {

    private final ServiceOrderService serviceOrderService;

    @GetMapping
    public R<PageResult<ServiceOrderResponse>> list(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateStart,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateEnd,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long memberId,
            @RequestParam(required = false) String memberName,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size) {
        return R.ok(serviceOrderService.search(dateStart, dateEnd, status, memberId, memberName, page, size));
    }

    @GetMapping("/{id}")
    public R<ServiceOrderResponse> get(@PathVariable Long id) {
        return R.ok(serviceOrderService.get(id));
    }

    @PostMapping
    public R<ServiceOrderResponse> create(
            @CurrentUser LoginUser user,
            @Valid @RequestBody ServiceOrderRequest request) {
        return R.ok(serviceOrderService.create(request, user.userId()));
    }

    @PutMapping("/{id}")
    public R<ServiceOrderResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody ServiceOrderRequest request) {
        return R.ok(serviceOrderService.update(id, request));
    }

    @PutMapping("/{id}/status")
    public R<ServiceOrderResponse> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody StatusRequest request) {
        return R.ok(serviceOrderService.updateStatus(id, request.getStatus()));
    }

    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        serviceOrderService.delete(id);
        return R.ok();
    }
}
