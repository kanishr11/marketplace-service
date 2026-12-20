package com.marketplace.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.marketplace.catalogue.entity.Product;
import com.marketplace.catalogue.entity.ProductStatus;
import com.marketplace.catalogue.entity.ProductVariant;
import com.marketplace.catalogue.repository.ProductRepository;
import com.marketplace.catalogue.repository.ProductVariantRepository;
import com.marketplace.category.entity.Category;
import com.marketplace.category.repository.CategoryRepository;
import com.marketplace.inventory.entity.ProductInventory;
import com.marketplace.inventory.repository.ProductInventoryRepository;
import com.marketplace.inventory.service.InventoryService;
import com.marketplace.order.entity.Order;
import com.marketplace.order.entity.OrderItem;
import com.marketplace.order.entity.OrderStatus;
import com.marketplace.order.entity.SellerOrder;
import com.marketplace.order.entity.SellerOrderStatus;
import com.marketplace.order.repository.OrderItemRepository;
import com.marketplace.order.repository.OrderRepository;
import com.marketplace.order.repository.OrderStatusHistoryRepository;
import com.marketplace.order.repository.SellerOrderRepository;
import com.marketplace.payment.entity.Payment;
import com.marketplace.payment.entity.PaymentStatus;
import com.marketplace.payment.repository.PaymentRepository;
import com.marketplace.payment.repository.PaymentTransactionRepository;
import com.marketplace.payment.repository.PaymentWebhookEventRepository;
import com.marketplace.payment.service.RazorpaySignatureVerifier;
import com.marketplace.seller.entity.SellerProfile;
import com.marketplace.seller.entity.SellerStatus;
import com.marketplace.seller.repository.SellerProfileRepository;
import com.marketplace.user.entity.User;
import com.marketplace.user.entity.UserStatus;
import com.marketplace.user.repository.UserRepository;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@TestPropertySource(properties = {
		"app.razorpay.webhook-secret=test-webhook-secret-for-junit-only"
})
class PaymentWebhookIntegrationTest {

	private static final String TEST_WEBHOOK_SECRET = "test-webhook-secret-for-junit-only";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private RazorpaySignatureVerifier signatureVerifier;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private SellerProfileRepository sellerProfileRepository;

	@Autowired
	private CategoryRepository categoryRepository;

	@Autowired
	private ProductRepository productRepository;

	@Autowired
	private ProductVariantRepository variantRepository;

	@Autowired
	private ProductInventoryRepository inventoryRepository;

	@Autowired
	private InventoryService inventoryService;

	@Autowired
	private OrderRepository orderRepository;

	@Autowired
	private SellerOrderRepository sellerOrderRepository;

	@Autowired
	private OrderItemRepository orderItemRepository;

	@Autowired
	private OrderStatusHistoryRepository orderHistoryRepository;

	@Autowired
	private PaymentRepository paymentRepository;

	@Autowired
	private PaymentTransactionRepository transactionRepository;

	@Autowired
	private PaymentWebhookEventRepository webhookEventRepository;

	@Test
	void invalidSignatureIsRejectedAndChangesNothing() throws Exception {
		SeededFixture fx = seedPendingOrderAndPayment(new BigDecimal("550.00"));
		String eventId = "evt_bad_" + fx.suffix();
		String payload = capturedPayload(fx.razorpayOrderId(), "pay_bad_" + fx.suffix(), 55000L, "INR");

		mockMvc.perform(post("/api/v1/payments/webhooks/razorpay")
						.contentType(MediaType.APPLICATION_JSON)
						.header("X-Razorpay-Signature", "deadbeefinvalid")
						.header("X-Razorpay-Event-Id", eventId)
						.content(payload))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_WEBHOOK_SIGNATURE"));

		assertThat(orderRepository.findById(fx.orderId()).orElseThrow().getStatus())
				.isEqualTo(OrderStatus.PENDING_PAYMENT);
		assertThat(paymentRepository.findById(fx.paymentId()).orElseThrow().getStatus())
				.isEqualTo(PaymentStatus.INITIATED);
		assertThat(webhookEventRepository.existsByEventId(eventId)).isFalse();
		assertThat(transactionRepository.existsByRazorpayPaymentId("pay_bad_" + fx.suffix())).isFalse();
	}

	@Test
	void duplicateValidWebhookConfirmsOrderOnlyOnce() throws Exception {
		SeededFixture fx = seedPendingOrderAndPayment(new BigDecimal("550.00"));
		String eventId = "evt_ok_" + fx.suffix();
		String rzpPaymentId = "pay_ok_" + fx.suffix();
		String payload = capturedPayload(fx.razorpayOrderId(), rzpPaymentId, 55000L, "INR");
		String signature = signatureVerifier.computeHmacSha256Hex(payload, TEST_WEBHOOK_SECRET);

		// First delivery -> confirms order
		mockMvc.perform(post("/api/v1/payments/webhooks/razorpay")
						.contentType(MediaType.APPLICATION_JSON)
						.header("X-Razorpay-Signature", signature)
						.header("X-Razorpay-Event-Id", eventId)
						.content(payload))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("ok"));

		// Second delivery (duplicate) -> idempotent 200, no extra rows or double-decrement
		mockMvc.perform(post("/api/v1/payments/webhooks/razorpay")
						.contentType(MediaType.APPLICATION_JSON)
						.header("X-Razorpay-Signature", signature)
						.header("X-Razorpay-Event-Id", eventId)
						.content(payload))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("ok"));

		assertThat(orderRepository.findById(fx.orderId()).orElseThrow().getStatus())
				.isEqualTo(OrderStatus.CONFIRMED);
		assertThat(paymentRepository.findById(fx.paymentId()).orElseThrow().getStatus())
				.isEqualTo(PaymentStatus.PAID);

		long confirmedHistoryCount = orderHistoryRepository.findByOrderIdOrderByCreatedAtDesc(fx.orderId()).stream()
				.filter(h -> h.getToStatus() == OrderStatus.CONFIRMED)
				.count();
		assertThat(confirmedHistoryCount).isEqualTo(1);

		long txCount = transactionRepository.findAll().stream()
				.filter(t -> rzpPaymentId.equals(t.getRazorpayPaymentId()))
				.count();
		assertThat(txCount).isEqualTo(1);

		long eventCount = webhookEventRepository.findAll().stream()
				.filter(e -> eventId.equals(e.getEventId()))
				.count();
		assertThat(eventCount).isEqualTo(1);

		ProductInventory inv = inventoryRepository.findByVariantId(fx.variantId()).orElseThrow();
		assertThat(inv.getQuantityOnHand()).isEqualTo(1);
		assertThat(inv.getQuantityReserved()).isZero();
	}

	private SeededFixture seedPendingOrderAndPayment(BigDecimal total) {
		String suffix = UUID.randomUUID().toString().substring(0, 8);

		User user = new User();
		user.setEmail("pay-" + suffix + "@example.com");
		user.setFullName("Payment Tester");
		user.setPasswordHash("hashed");
		user.setStatus(UserStatus.ACTIVE);
		user = userRepository.save(user);

		SellerProfile seller = new SellerProfile();
		seller.setUser(user);
		seller.setStoreName("Pay Store " + suffix);
		seller.setStoreSlug("pay-store-" + suffix);
		seller.setBusinessName("Pay Biz " + suffix);
		seller.setStatus(SellerStatus.APPROVED);
		seller = sellerProfileRepository.save(seller);

		Category category = new Category();
		category.setName("Pay Cat " + suffix);
		category.setSlug("pay-cat-" + suffix);
		category = categoryRepository.save(category);

		Product product = new Product();
		product.setSellerProfile(seller);
		product.setCategory(category);
		product.setTitle("Pay Product " + suffix);
		product.setSlug("pay-prod-" + suffix);
		product.setStatus(ProductStatus.ACTIVE);
		product = productRepository.save(product);

		ProductVariant variant = new ProductVariant();
		variant.setProduct(product);
		variant.setSku("PAY-SKU-" + suffix.toUpperCase());
		variant.setTitle("Default");
		variant.setPrice(new BigDecimal("500.00"));
		variant = variantRepository.save(variant);

		ProductInventory inv = new ProductInventory();
		inv.setVariant(variant);
		inv.setQuantityOnHand(2);
		inv.setQuantityReserved(0);
		inv.setLowStockThreshold(1);
		inventoryRepository.save(inv);

		UUID reservationId = inventoryService.reserve(
				variant.getId(),
				1,
				"ORD-PAY-" + suffix,
				Instant.now().plus(Duration.ofMinutes(15))
		);

		Order order = new Order();
		order.setOrderNumber("ORD-PAY-" + suffix);
		order.setCustomer(user);
		order.setShipFullName("Buyer");
		order.setShipPhone("+919876543210");
		order.setShipLine1("1 Main Rd");
		order.setShipCity("Bengaluru");
		order.setShipState("KA");
		order.setShipPostalCode("560001");
		order.setShipCountry("IN");
		order.setSubtotal(new BigDecimal("500.00"));
		order.setDeliveryCharge(new BigDecimal("50.00"));
		order.setTotal(total);
		order.setStatus(OrderStatus.PENDING_PAYMENT);
		order = orderRepository.save(order);

		SellerOrder so = new SellerOrder();
		so.setOrder(order);
		so.setSellerProfile(seller);
		so.setSubtotal(new BigDecimal("500.00"));
		so.setStatus(SellerOrderStatus.PENDING);
		so = sellerOrderRepository.save(so);

		OrderItem item = new OrderItem();
		item.setSellerOrder(so);
		item.setVariant(variant);
		item.setReservationId(reservationId);
		item.setProductTitle(product.getTitle());
		item.setVariantTitle(variant.getTitle());
		item.setSku(variant.getSku());
		item.setUnitPrice(new BigDecimal("500.00"));
		item.setQuantity(1);
		item.setLineTotal(new BigDecimal("500.00"));
		orderItemRepository.save(item);

		String rzpOrderId = "order_" + suffix;
		Payment payment = new Payment();
		payment.setOrder(order);
		payment.setRazorpayOrderId(rzpOrderId);
		payment.setAmount(total);
		payment.setCurrency("INR");
		payment.setStatus(PaymentStatus.INITIATED);
		payment = paymentRepository.save(payment);

		return new SeededFixture(suffix, order.getId(), payment.getId(), rzpOrderId, variant.getId());
	}

	private static String capturedPayload(String razorpayOrderId, String razorpayPaymentId, long amountPaise, String currency) {
		return """
				{
				  "event": "payment.captured",
				  "payload": {
				    "payment": {
				      "entity": {
				        "id": "%s",
				        "order_id": "%s",
				        "amount": %d,
				        "currency": "%s",
				        "status": "captured"
				      }
				    }
				  }
				}
				""".formatted(razorpayPaymentId, razorpayOrderId, amountPaise, currency);
	}

	private record SeededFixture(
			String suffix,
			UUID orderId,
			UUID paymentId,
			String razorpayOrderId,
			UUID variantId
	) {
	}
}
