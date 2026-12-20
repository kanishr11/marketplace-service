package com.marketplace.payment.dto;

import com.marketplace.payment.entity.PaymentStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PaymentStatusResponse(
		UUID paymentId,
		UUID orderId,
		String razorpayOrderId,
		BigDecimal amount,
		String currency,
		PaymentStatus status,
		Instant createdAt,
		Instant updatedAt
) {
}
