package com.hyunjun.backend.payment.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaymentTest {

    @Test
    void 새_결제_시도는_READY다() {
        // when
        Payment payment = new Payment(1L, PaymentProvider.TOSS, "a1B2c3", 30_000);

        // then
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.READY);
        assertThat(payment.getPaymentKey()).isNull();
    }

    @Test
    void 결제사_주문번호는_영문_숫자_기호_6자에서_64자다() {
        // when & then
        assertThatCode(() -> new Payment(1L, PaymentProvider.TOSS, "abc-_=", 1))
                .doesNotThrowAnyException();
        assertThatCode(() -> new Payment(1L, PaymentProvider.TOSS, "a".repeat(64), 1))
                .doesNotThrowAnyException();

        assertThatThrownBy(() -> new Payment(1L, PaymentProvider.TOSS, "abcde", 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Payment(1L, PaymentProvider.TOSS, "a".repeat(65), 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Payment(1L, PaymentProvider.TOSS, "abc 123", 1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 결제_금액은_0보다_커야_한다() {
        // when & then
        assertThatThrownBy(() -> new Payment(1L, PaymentProvider.TOSS, "abcdef", 0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}