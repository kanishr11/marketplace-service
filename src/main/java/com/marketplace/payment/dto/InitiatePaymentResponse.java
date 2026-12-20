package com.marketplace.payment.dto;

import com.marketplace.payment.entity.PaymentStatus;
import java.math.BigDecimal;
import java.util.UUID;

public record InitiatePaymentResponse(
		UUID paymentId,
		UUID orderId,
		String razorpayOrderId,
		BigDecimal amount,
		String currency,
		PaymentStatus status,
		String keyId
) {
}
