package com.hyunjun.backend.payment.repository;

import com.hyunjun.backend.payment.domain.PaymentCancel;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentCancelRepository extends JpaRepository<PaymentCancel, Long> {
}
