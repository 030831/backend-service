package com.hyunjun.backend.payment.toss;

public sealed interface TossResult {
    record Success(TossPayment payment) implements TossResult {}
    record Rejected(String code, String message) implements TossResult {}
    record Unknown(String reason) implements TossResult {}
}
