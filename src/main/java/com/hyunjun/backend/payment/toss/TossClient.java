package com.hyunjun.backend.payment.toss;

public interface TossClient {
    TossResult confirm(String paymentKey, String orderId, long amount);
    TossResult getPayment(String paymentKey);
    TossResult cancel(String paymentKey, String cancelReason,
                      Long cancelAmount, String idempotencyKey);
}
