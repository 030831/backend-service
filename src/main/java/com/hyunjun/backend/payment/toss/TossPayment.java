package com.hyunjun.backend.payment.toss;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;
import java.util.List;

public record TossPayment(
        String paymentKey,
        String orderId,
        String status,
        long totalAmount,
        long balanceAmount,
        Instant approvedAt,
        @JsonProperty("isPartialCancelable")
        boolean partialCancelable,
        List<Cancel> cancels
) {
    public record Cancel(String transactionKey, long cancelAmount,
                         String cancelStatus, Instant canceledAt) {

    }
}
