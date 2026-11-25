package com.hyunjun.backend.payment;

import com.hyunjun.backend.account.service.AccountService;
import com.hyunjun.backend.payment.domain.CancelReason;
import com.hyunjun.backend.payment.domain.Payment;
import com.hyunjun.backend.payment.domain.PaymentCancel;
import com.hyunjun.backend.payment.domain.PaymentCancelStatus;
import com.hyunjun.backend.payment.domain.PaymentProvider;
import com.hyunjun.backend.payment.domain.PaymentStatus;
import com.hyunjun.backend.payment.repository.PaymentCancelRepository;
import com.hyunjun.backend.payment.repository.PaymentRepository;
import com.hyunjun.backend.support.IntegrationTestSupport;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

import static org.assertj.core.api.Assertions.*;

class PaymentPersistenceTest extends IntegrationTestSupport {

    @Autowired
    AccountService accountService;

    @Autowired
    PaymentRepository paymentRepository;

    @Autowired
    PaymentCancelRepository paymentCancelRepository;

    Long orderId;

    @BeforeEach
    void 주문_하나를_만든다() {
        Long buyerId = accountService.register("buyer@example.com", "구매자", PASSWORD);

        jdbcTemplate.update(
                "INSERT INTO orders (account_id, status, total_amount, pay_amount, refunded_amount, " +
                        "recipient_name, recipient_phone, zip_code, address1, idempotency_key, " +
                        "expires_at, created_at, updated_at) " +
                        "VALUES (?, 'PENDING_PAYMENT', 30000, 30000, 0, '영희', '010-1234-5678', '04254', " +
                        "'서울 중구 세종대로', 'order-key-1', NOW(6) + INTERVAL 30 MINUTE, NOW(6), NOW(6))",
                buyerId
        );

        orderId = jdbcTemplate.queryForObject("SELECT id FROM orders WHERE account_id = ?", Long.class, buyerId);
    }

    @Test
    void 결제_시도를_저장하면_READY로_읽힌다() {
        // given
        Payment payment = new Payment(orderId, PaymentProvider.TOSS, "toss-order-1", 30_000);

        // when
        Long id = paymentRepository.save(payment).getId();
        Payment found = paymentRepository.findById(id).orElseThrow();

        // then
        assertThat(found.getStatus()).isEqualTo(PaymentStatus.READY);
        assertThat(found.getProviderOrderId()).isEqualTo("toss-order-1");
        assertThat(found.getCreatedAt()).isNotNull();
    }

    @Test
    void 같은_결제사_주문번호는_두_번_저장할_수_없다() {
        // given
        paymentRepository.save(new Payment(orderId, PaymentProvider.TOSS, "toss-order-1", 30_000));

        // when & then
        assertThatThrownBy(() -> paymentRepository.save(
                new Payment(orderId, PaymentProvider.TOSS, "toss-order-1", 30_000)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void paymentKey가_없는_시도는_여러_개_저장된다() {
        // when
        paymentRepository.save(new Payment(orderId, PaymentProvider.TOSS, "toss-order-1", 30_000));
        paymentRepository.save(new Payment(orderId, PaymentProvider.TOSS, "toss-order-2", 30_000));

        // then
        assertThat(paymentRepository.count()).isEqualTo(2);
    }

    @Test
    void 같은_멱등키의_취소_요청은_두_번_저장할_수_없다() {
        // given
        Long paymentId = paymentRepository.save(
                new Payment(orderId, PaymentProvider.TOSS, "toss-order-1", 30_000)
        ).getId();

        // when
        PaymentCancel saved = paymentCancelRepository.save(
                new PaymentCancel(paymentId, 10_000, CancelReason.CHANGED_MIND, null, "cancel-key-1")
        );

        // then
        assertThat(paymentCancelRepository.findById(saved.getId()).orElseThrow().getStatus())
                .isEqualTo(PaymentCancelStatus.REQUESTED);

        // when & then
        assertThatThrownBy(() -> paymentCancelRepository.save(
                new PaymentCancel(paymentId, 10_000, CancelReason.CHANGED_MIND, null, "cancel-key-1")
        )).isInstanceOf(DataIntegrityViolationException.class);
    }
}
