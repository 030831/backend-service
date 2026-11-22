package com.hyunjun.backend.order.service;

import com.hyunjun.backend.common.dto.PageResponse;
import com.hyunjun.backend.order.dto.OrderResponse;
import com.hyunjun.backend.order.exception.OrderNotFoundException;
import com.hyunjun.backend.order.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class OrderQueryService {

    private final OrderRepository orderRepository;

    @Transactional(readOnly = true)
    public Optional<OrderResponse> findByIdempotencyKey(Long accountId, String idempotencyKey) {
        return orderRepository.findByAccountIdAndIdempotencyKey(accountId, idempotencyKey)
                .map(OrderResponse::from);
    }

    @Transactional(readOnly = true)
    public OrderResponse getMyOrder(Long orderId, Long accountId) {
        return orderRepository.findWithLinesByIdAndAccountId(orderId, accountId)
                .map(OrderResponse::from)
                .orElseThrow(() -> new OrderNotFoundException("주문을 찾을 수 없습니다."));
    }

    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> findMyOrders(Long accountId, Pageable pageable) {
        Page<Long> idPage = orderRepository.findMyOrderIds(accountId, pageable);

        List<OrderResponse> content = findOrders(accountId, idPage.getContent());

        return new PageResponse<>(content, idPage.getNumber(),
                idPage.getSize(), idPage.getTotalElements(),
                idPage.getTotalPages());
    }

    private List<OrderResponse> findOrders(Long accountId, List<Long> orderIds) {
        if (orderIds.isEmpty()) {
            return List.of();
        }

        return orderRepository.findAllWithLinesByAccountIdAndIdIn(accountId, orderIds).stream()
                .map(OrderResponse::from)
                .toList();
    }
}
