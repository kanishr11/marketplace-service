package com.marketplace.payment.controller;

import com.marketplace.payment.dto.InitiatePaymentRequest;
import com.marketplace.payment.dto.InitiatePaymentResponse;
import com.marketplace.payment.dto.PaymentStatusResponse;
import com.marketplace.payment.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Payments", description = "Razorpay payment initiation, status, and signed webhooks")
@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {

	private final PaymentService paymentService;

	public PaymentController(PaymentService paymentService) {
		this.paymentService = paymentService;
	}

	@Operation(summary = "Initiate Razorpay payment for own PENDING_PAYMENT order", security = @SecurityRequirement(name = "bearerAuth"))
	@PostMapping("/initiate")
	public ResponseEntity<InitiatePaymentResponse> initiate(@Valid @RequestBody InitiatePaymentRequest request) {
		return ResponseEntity.ok(paymentService.initiatePayment(request.orderId()));
	}

	@Operation(summary = "Razorpay webhook (public, HMAC-SHA256 signature verified)")
	@PostMapping("/webhooks/razorpay")
	public ResponseEntity<Map<String, String>> webhook(
			@RequestBody String rawBody,
			@RequestHeader(value = "X-Razorpay-Signature", required = false) String signature,
			@RequestHeader(value = "X-Razorpay-Event-Id", required = false) String eventId
	) {
		paymentService.handleWebhook(rawBody, signature, eventId);
		return ResponseEntity.ok(Map.of("status", "ok"));
	}

	@Operation(summary = "Get payment status for own order", security = @SecurityRequirement(name = "bearerAuth"))
	@GetMapping("/order/{orderId}")
	public ResponseEntity<PaymentStatusResponse> getStatus(@PathVariable UUID orderId) {
		return ResponseEntity.ok(paymentService.getPaymentStatus(orderId));
	}
}
