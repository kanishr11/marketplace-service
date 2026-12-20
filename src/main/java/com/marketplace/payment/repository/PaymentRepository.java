package com.marketplace.payment.repository;

import com.marketplace.payment.entity.Payment;
import com.marketplace.payment.entity.PaymentStatus;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT p FROM Payment p JOIN FETCH p.order WHERE p.razorpayOrderId = :razorpayOrderId")
	Optional<Payment> findByRazorpayOrderIdForUpdate(@Param("razorpayOrderId") String razorpayOrderId);

	Optional<Payment> findFirstByOrderIdAndStatusInOrderByCreatedAtDesc(UUID orderId, List<PaymentStatus> statuses);

	Optional<Payment> findFirstByOrderIdOrderByCreatedAtDesc(UUID orderId);
}
