package com.hyunjun.backend.payment.domain;

import lombok.Getter;

@Getter
public enum CancelReason {
    CHANGED_MIND("단순 변심"),
    WRONG_ORDER("잘못 주문함"),
    OTHER("기타"),
    LATE_APPROVAL("결제 확인 실패로 자동 취소");

    private final String label;

    CancelReason(String label) {
        this.label = label;
    }
}
