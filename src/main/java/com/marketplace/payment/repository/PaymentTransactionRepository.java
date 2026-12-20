package com.marketplace.payment.repository;

import com.marketplace.payment.entity.PaymentTransaction;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, UUID> {

	boolean existsByRazorpayPaymentId(String razorpayPaymentId);
}
