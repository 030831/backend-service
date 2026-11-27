package com.hyunjun.backend.payment.domain;

import com.hyunjun.backend.common.domain.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.regex.Pattern;

@Entity
@Table(name = "payments")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Payment extends BaseTimeEntity {

    private static final Pattern PROVIDER_ORDER_ID = Pattern.compile("[A-Za-z0-9_=-]{6,64}");

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long orderId;

    @Column(nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    private PaymentProvider provider;

    @Column(nullable = false, length = 64)
    private String providerOrderId;

    @Column(length = 200)
    private String paymentKey;

    @Column(length = 200)
    private String requestedPaymentKey;

    @Column(nullable = false)
    private long amount;

    @Column(nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    private PaymentStatus status;

    private Boolean partialCancelable;

    private Instant authenticatedAt;

    private Instant lastConfirmRequestedAt;

    private Instant approvedAt;

    @Column(length = 100)
    private String failureCode;

    @Column(length = 200)
    private String reviewReason;

    public Payment(Long orderId, PaymentProvider provider, String providerOrderId, long amount) {
        if (orderId == null) {
            throw new IllegalArgumentException("주문 아이디가 비어 있습니다.");
        }

        if (provider == null) {
            throw new IllegalArgumentException("결제사가 비어 있습니다.");
        }

        if (providerOrderId == null || !PROVIDER_ORDER_ID.matcher(providerOrderId).matches()) {
            throw new IllegalArgumentException("결제사 주문번호는 영문·숫자·-·_·= 6~64자여야 합니다.");
        }

        if (amount <= 0) {
            throw new IllegalArgumentException("결제 금액은 0보다 커야 합니다.");
        }

        this.orderId = orderId;
        this.provider = provider;
        this.providerOrderId = providerOrderId;
        this.amount = amount;
        this.status = PaymentStatus.READY;
    }
}
