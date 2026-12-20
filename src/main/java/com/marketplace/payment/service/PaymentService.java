package com.marketplace.payment.service;

import com.marketplace.common.exception.BusinessRuleException;
import com.marketplace.common.exception.ConflictException;
import com.marketplace.common.exception.ResourceNotFoundException;
import com.marketplace.common.security.CurrentUser;
import com.marketplace.inventory.service.InventoryService;
import com.marketplace.order.entity.Order;
import com.marketplace.order.entity.OrderStatus;
import com.marketplace.order.repository.OrderRepository;
import com.marketplace.order.service.OrderService;
import com.marketplace.payment.config.RazorpayProperties;
import com.marketplace.payment.dto.InitiatePaymentResponse;
import com.marketplace.payment.dto.PaymentStatusResponse;
import com.marketplace.payment.entity.Payment;
import com.marketplace.payment.entity.PaymentStatus;
import com.marketplace.payment.entity.PaymentTransaction;
import com.marketplace.payment.entity.PaymentWebhookEvent;
import com.marketplace.payment.repository.PaymentRepository;
import com.marketplace.payment.repository.PaymentTransactionRepository;
import com.marketplace.payment.repository.PaymentWebhookEventRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Slf4j
@Service
public class PaymentService {

	private static final String CURRENCY_INR = "INR";

	private final PaymentRepository paymentRepository;
	private final PaymentTransactionRepository transactionRepository;
	private final PaymentWebhookEventRepository webhookEventRepository;
	private final OrderRepository orderRepository;
	private final OrderService orderService;
	private final InventoryService inventoryService;
	private final RazorpayClient razorpayClient;
	private final RazorpaySignatureVerifier signatureVerifier;
	private final RazorpayProperties razorpayProperties;
	private final CurrentUser currentUser;
	private final ObjectMapper objectMapper;

	public PaymentService(
			PaymentRepository paymentRepository,
			PaymentTransactionRepository transactionRepository,
			PaymentWebhookEventRepository webhookEventRepository,
			OrderRepository orderRepository,
			OrderService orderService,
			InventoryService inventoryService,
			RazorpayClient razorpayClient,
			RazorpaySignatureVerifier signatureVerifier,
			RazorpayProperties razorpayProperties,
			CurrentUser currentUser,
			ObjectMapper objectMapper
	) {
		this.paymentRepository = paymentRepository;
		this.transactionRepository = transactionRepository;
		this.webhookEventRepository = webhookEventRepository;
		this.orderRepository = orderRepository;
		this.orderService = orderService;
		this.inventoryService = inventoryService;
		this.razorpayClient = razorpayClient;
		this.signatureVerifier = signatureVerifier;
		this.razorpayProperties = razorpayProperties;
		this.currentUser = currentUser;
		this.objectMapper = objectMapper;
	}

	@Transactional
	public InitiatePaymentResponse initiatePayment(UUID orderId) {
		Order order = orderRepository.findByIdAndCustomerIdForUpdate(orderId, currentUser.id())
				.orElseThrow(() -> new ResourceNotFoundException("Order not found"));

		if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
			throw new ConflictException("ORDER_NOT_PAYABLE", "Order is not awaiting payment");
		}

		List<UUID> reservationIds = orderService.getOrderReservationIds(order.getId());
		if (inventoryService.hasExpiredReservation(reservationIds, Instant.now())) {
			throw new ConflictException("RESERVATION_EXPIRED", "Order reservation has expired");
		}

		// Reuse existing INITIATED or PAID payment rather than creating duplicates.
		Payment existing = paymentRepository
				.findFirstByOrderIdAndStatusInOrderByCreatedAtDesc(
						order.getId(),
						List.of(PaymentStatus.INITIATED, PaymentStatus.PAID)
				)
				.orElse(null);
		if (existing != null) {
			return toInitiateResponse(existing);
		}

		BigDecimal amount = order.getTotal().setScale(2, RoundingMode.HALF_UP);
		long amountInPaise = amount.movePointRight(2).longValueExact();
		String razorpayOrderId = razorpayClient.createOrder(amountInPaise, CURRENCY_INR, order.getOrderNumber());

		Payment payment = new Payment();
		payment.setOrder(order);
		payment.setRazorpayOrderId(razorpayOrderId);
		payment.setAmount(amount);
		payment.setCurrency(CURRENCY_INR);
		payment.setStatus(PaymentStatus.INITIATED);
		Payment saved = paymentRepository.save(payment);

		return toInitiateResponse(saved);
	}

	@Transactional
	public void handleWebhook(String rawBody, String signatureHeader, String eventIdHeader) {
		if (!signatureVerifier.isValidSignature(rawBody, signatureHeader, razorpayProperties.getWebhookSecret())) {
			throw new BusinessRuleException("INVALID_WEBHOOK_SIGNATURE", "Invalid Razorpay webhook signature");
		}

		JsonNode root;
		try {
			root = objectMapper.readTree(rawBody);
		} catch (Exception ex) {
			throw new BusinessRuleException("INVALID_WEBHOOK_PAYLOAD", "Malformed webhook payload");
		}

		String eventType = root.path("event").asString("unknown");
		String eventId = resolveEventId(eventIdHeader, root, rawBody);

		if (webhookEventRepository.existsByEventId(eventId)) {
			log.info("Ignoring duplicate Razorpay webhook eventId={}", eventId);
			return;
		}

		JsonNode entity = root.path("payload").path("payment").path("entity");
		String razorpayOrderId = entity.path("order_id").asString("");
		String razorpayPaymentId = entity.path("id").asString("");

		if ("payment.captured".equals(eventType) && !razorpayOrderId.isBlank()) {
			handlePaymentCaptured(razorpayOrderId, razorpayPaymentId, entity, eventType);
		} else if ("payment.failed".equals(eventType) && !razorpayOrderId.isBlank()) {
			handlePaymentFailed(razorpayOrderId, razorpayPaymentId, entity, eventType);
		}

		PaymentWebhookEvent event = new PaymentWebhookEvent();
		event.setEventId(eventId);
		event.setEventType(eventType);
		event.setPayload(rawBody);
		webhookEventRepository.save(event);
	}

	@Transactional(readOnly = true)
	public PaymentStatusResponse getPaymentStatus(UUID orderId) {
		orderRepository.findByIdAndCustomerId(orderId, currentUser.id())
				.orElseThrow(() -> new ResourceNotFoundException("Order not found"));

		Payment payment = paymentRepository.findFirstByOrderIdOrderByCreatedAtDesc(orderId)
				.orElseThrow(() -> new ResourceNotFoundException("Payment not found for order"));

		return new PaymentStatusResponse(
				payment.getId(),
				payment.getOrder().getId(),
				payment.getRazorpayOrderId(),
				payment.getAmount(),
				payment.getCurrency(),
				payment.getStatus(),
				payment.getCreatedAt(),
				payment.getUpdatedAt()
		);
	}

	private void handlePaymentCaptured(
			String razorpayOrderId,
			String razorpayPaymentId,
			JsonNode entity,
			String eventType
	) {
		Payment payment = paymentRepository.findByRazorpayOrderIdForUpdate(razorpayOrderId)
				.orElseThrow(() -> new ResourceNotFoundException("Payment not found for Razorpay order"));

		long payloadAmountPaise = entity.path("amount").asLong(-1L);
		String payloadCurrency = entity.path("currency").asString("");
		long expectedPaise = payment.getAmount().setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact();

		if (payloadAmountPaise != expectedPaise || !payment.getCurrency().equalsIgnoreCase(payloadCurrency)) {
			throw new BusinessRuleException("PAYMENT_AMOUNT_MISMATCH", "Captured payment amount or currency does not match order");
		}

		recordTransactionIfNew(payment, razorpayPaymentId, "CAPTURED",
				BigDecimal.valueOf(payloadAmountPaise, 2), eventType);

		if (payment.getStatus() != PaymentStatus.PAID) {
			payment.setStatus(PaymentStatus.PAID);
			paymentRepository.save(payment);
		}

		// Only place where orders transition to CONFIRMED: verified server-side webhook.
		orderService.confirmOrder(payment.getOrder().getId());
	}

	private void handlePaymentFailed(
			String razorpayOrderId,
			String razorpayPaymentId,
			JsonNode entity,
			String eventType
	) {
		Payment payment = paymentRepository.findByRazorpayOrderIdForUpdate(razorpayOrderId).orElse(null);
		if (payment == null) {
			return;
		}
		long payloadAmountPaise = entity.path("amount").asLong(0L);
		recordTransactionIfNew(payment, razorpayPaymentId, "FAILED",
				BigDecimal.valueOf(Math.max(payloadAmountPaise, 0L), 2), eventType);

		// Keep order PENDING_PAYMENT so the customer can retry.
		if (payment.getStatus() == PaymentStatus.INITIATED) {
			payment.setStatus(PaymentStatus.FAILED);
			paymentRepository.save(payment);
		}
	}

	private void recordTransactionIfNew(
			Payment payment,
			String razorpayPaymentId,
			String status,
			BigDecimal amount,
			String eventType
	) {
		if (razorpayPaymentId == null || razorpayPaymentId.isBlank()) {
			return;
		}
		if (transactionRepository.existsByRazorpayPaymentId(razorpayPaymentId)) {
			return;
		}
		PaymentTransaction tx = new PaymentTransaction();
		tx.setPayment(payment);
		tx.setRazorpayPaymentId(razorpayPaymentId);
		tx.setStatus(status);
		tx.setAmount(amount.setScale(2, RoundingMode.HALF_UP));
		tx.setRawEventType(eventType);
		transactionRepository.save(tx);
	}

	private InitiatePaymentResponse toInitiateResponse(Payment payment) {
		return new InitiatePaymentResponse(
				payment.getId(),
				payment.getOrder().getId(),
				payment.getRazorpayOrderId(),
				payment.getAmount(),
				payment.getCurrency(),
				payment.getStatus(),
				razorpayProperties.getKeyId()
		);
	}

	private static String resolveEventId(String headerEventId, JsonNode root, String rawBody) {
		if (headerEventId != null && !headerEventId.isBlank()) {
			return headerEventId.trim();
		}
		String payloadId = root.path("id").asString("");
		if (!payloadId.isBlank()) {
			return payloadId;
		}
		try {
			byte[] hash = MessageDigest.getInstance("SHA-256").digest(rawBody.getBytes(StandardCharsets.UTF_8));
			return "sha256:" + HexFormat.of().formatHex(hash).substring(0, 48);
		} catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException("SHA-256 unavailable", ex);
		}
	}
}
