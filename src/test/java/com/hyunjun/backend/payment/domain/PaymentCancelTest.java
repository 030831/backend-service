package com.hyunjun.backend.payment.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaymentCancelTest {

    @Test
    void 새_취소_요청은_REQUESTED이다() {
        // when
        PaymentCancel cancel = new PaymentCancel(1L, 10_000, CancelReason.CHANGED_MIND, null, "key-1");

        // then
        assertThat(cancel.getStatus()).isEqualTo(PaymentCancelStatus.REQUESTED);
    }

    @Test
    void 기타_사유는_직접_입력이_있어야_한다() {
        // when & then
        assertThatCode(() -> new PaymentCancel(1L, 1, CancelReason.OTHER, "색이 달라요", "key-1"))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> new PaymentCancel(1L, 1, CancelReason.OTHER, null, "key-1"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PaymentCancel(1L, 1, CancelReason.OTHER, " ", "key-1"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 직접_입력은_200자까지다() {
        // when & then
        assertThatCode(() -> new PaymentCancel(1L, 1, CancelReason.WRONG_ORDER, "가".repeat(200), "key-1"))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> new PaymentCancel(1L, 1, CancelReason.WRONG_ORDER, "가".repeat(201), "key-1"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 취소_금액은_0보다_커야_한다() {
        // when & then
        assertThatThrownBy(() -> new PaymentCancel(1L, 0, CancelReason.CHANGED_MIND, null, "key-1"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}