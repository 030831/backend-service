package com.hyunjun.backend.payment.domain;

import com.hyunjun.backend.common.domain.BaseTimeEntity;
import com.hyunjun.backend.common.domain.DomainText;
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

@Entity
@Table(name = "payment_cancels")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PaymentCancel extends BaseTimeEntity {

    public static final int REASON_DETAIL_MAX_LENGTH = 200;
    public static final int IDEMPOTENCY_KEY_MAX_LENGTH = 64;

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long paymentId;

    @Column(nullable = false)
    private long amount;

    @Column(nullable = false, length = 30)
    @Enumerated(EnumType.STRING)
    private CancelReason reason;

    @Column(length = REASON_DETAIL_MAX_LENGTH)
    private String reasonDetail;

    @Column(nullable = false, length = IDEMPOTENCY_KEY_MAX_LENGTH)
    private String idempotencyKey;

    @Column(nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    private PaymentCancelStatus status;

    @Column(length = 64)
    private String transactionKey;

    @Column(length = 100)
    private String failureCode;

    private Instant completedAt;

    public PaymentCancel(Long paymentId, long amount, CancelReason reason, String reasonDetail, String idempotencyKey) {
        if (paymentId == null) {
            throw new IllegalArgumentException("결제 아이디가 비어 있습니다.");
        }

        if (amount <= 0) {
            throw new IllegalArgumentException("취소 금액은 0보다 커야 합니다.");
        }

        if (reason == null) {
            throw new IllegalArgumentException("취소 사유가 비어 있습니다.");
        }

        if (reason == CancelReason.OTHER) {
            DomainText.required(reasonDetail, REASON_DETAIL_MAX_LENGTH, "기타 사유");
        } else {
            DomainText.optional(reasonDetail, REASON_DETAIL_MAX_LENGTH, "취소 사유 상세");
        }

        this.paymentId = paymentId;
        this.amount = amount;
        this.reason = reason;
        this.reasonDetail = reasonDetail;
        this.idempotencyKey = DomainText.required(idempotencyKey, IDEMPOTENCY_KEY_MAX_LENGTH, "멱등키");
        this.status = PaymentCancelStatus.REQUESTED;
    }
}
