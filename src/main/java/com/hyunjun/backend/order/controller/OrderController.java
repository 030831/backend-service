package com.hyunjun.backend.order.controller;

import com.hyunjun.backend.common.dto.PageResponse;
import com.hyunjun.backend.common.security.LoginPrincipal;
import com.hyunjun.backend.order.dto.OrderCancelRequest;
import com.hyunjun.backend.order.dto.OrderCreateRequest;
import com.hyunjun.backend.order.dto.OrderResponse;
import com.hyunjun.backend.order.dto.PaymentConfirmRequest;
import com.hyunjun.backend.order.service.OrderQueryService;
import com.hyunjun.backend.order.service.OrderService;
import com.hyunjun.backend.order.service.OrderStateService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@RequestMapping("/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final OrderQueryService orderQueryService;
    private final OrderStateService orderStateService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse place(@Valid @RequestBody OrderCreateRequest request, @AuthenticationPrincipal LoginPrincipal principal) {
        return orderService.place(
                principal.id(),
                request,
                Instant.now()
        );
    }

    @GetMapping("/me")
    public PageResponse<OrderResponse> findMyOrders(@AuthenticationPrincipal LoginPrincipal principal,
                                                    @RequestParam(defaultValue = "0") @Min(0) int page,
                                                    @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return orderQueryService.findMyOrders(principal.id(), PageRequest.of(page, size));
    }

    @GetMapping("/{orderId}")
    public OrderResponse getMyOrder(@PathVariable Long orderId, @AuthenticationPrincipal LoginPrincipal principal) {
        return orderQueryService.getMyOrder(orderId, principal.id());
    }

    @PostMapping("/{orderId}/payment")
    public OrderResponse confirmPayment(@PathVariable Long orderId, @Valid @RequestBody PaymentConfirmRequest request, @AuthenticationPrincipal LoginPrincipal principal) {
        return orderStateService.confirmPayment(orderId, principal.id(), request.amount(), Instant.now());
    }

    @PostMapping("/{orderId}/cancel")
    public OrderResponse cancel(@PathVariable Long orderId, @Valid @RequestBody OrderCancelRequest request, @AuthenticationPrincipal LoginPrincipal principal) {
        return orderStateService.cancel(orderId, principal.id(), request.lineIds(), Instant.now());
    }
}
