package com.marketplace.order.service;

import com.marketplace.cart.entity.Cart;
import com.marketplace.cart.entity.CartItem;
import com.marketplace.cart.repository.CartItemRepository;
import com.marketplace.cart.repository.CartRepository;
import com.marketplace.catalogue.entity.ProductStatus;
import com.marketplace.catalogue.entity.ProductVariant;
import com.marketplace.catalogue.repository.ProductVariantRepository;
import com.marketplace.common.exception.BusinessRuleException;
import com.marketplace.common.exception.ConflictException;
import com.marketplace.common.exception.ResourceNotFoundException;
import com.marketplace.common.security.CurrentUser;
import com.marketplace.inventory.service.InventoryService;
import com.marketplace.notification.service.NotificationService;
import com.marketplace.order.dto.AddressSnapshotResponse;
import com.marketplace.order.dto.OrderItemResponse;
import com.marketplace.order.dto.OrderResponse;
import com.marketplace.order.dto.PlaceOrderRequest;
import com.marketplace.order.dto.SellerOrderGroupResponse;
import com.marketplace.order.dto.SellerSubOrderResponse;
import com.marketplace.order.entity.Order;
import com.marketplace.order.entity.OrderItem;
import com.marketplace.order.entity.OrderStatus;
import com.marketplace.order.entity.OrderStatusHistory;
import com.marketplace.order.entity.SellerOrder;
import com.marketplace.order.entity.SellerOrderStatus;
import com.marketplace.order.repository.OrderItemRepository;
import com.marketplace.order.repository.OrderRepository;
import com.marketplace.order.repository.OrderStatusHistoryRepository;
import com.marketplace.order.repository.SellerOrderRepository;
import com.marketplace.seller.entity.SellerProfile;
import com.marketplace.seller.entity.SellerStatus;
import com.marketplace.seller.repository.SellerProfileRepository;
import com.marketplace.user.entity.UserAddress;
import com.marketplace.user.repository.UserRepository;
import com.marketplace.user.service.AddressService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

	private static final Duration RESERVATION_TTL = Duration.ofMinutes(15);
	private static final DateTimeFormatter ORDER_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneOffset.UTC);
	private static final SecureRandom SECURE_RANDOM = new SecureRandom();

	private final OrderRepository orderRepository;
	private final SellerOrderRepository sellerOrderRepository;
	private final OrderItemRepository orderItemRepository;
	private final OrderStatusHistoryRepository historyRepository;
	private final CartRepository cartRepository;
	private final CartItemRepository cartItemRepository;
	private final ProductVariantRepository variantRepository;
	private final SellerProfileRepository sellerProfileRepository;
	private final UserRepository userRepository;
	private final AddressService addressService;
	private final InventoryService inventoryService;
	private final NotificationService notificationService;
	private final CurrentUser currentUser;
	private final BigDecimal deliveryCharge;

	public OrderService(
			OrderRepository orderRepository,
			SellerOrderRepository sellerOrderRepository,
			OrderItemRepository orderItemRepository,
			OrderStatusHistoryRepository historyRepository,
			CartRepository cartRepository,
			CartItemRepository cartItemRepository,
			ProductVariantRepository variantRepository,
			SellerProfileRepository sellerProfileRepository,
			UserRepository userRepository,
			AddressService addressService,
			InventoryService inventoryService,
			NotificationService notificationService,
			CurrentUser currentUser,
			@Value("${app.checkout.delivery-charge:50.00}") BigDecimal deliveryCharge
	) {
		this.orderRepository = orderRepository;
		this.sellerOrderRepository = sellerOrderRepository;
		this.orderItemRepository = orderItemRepository;
		this.historyRepository = historyRepository;
		this.cartRepository = cartRepository;
		this.cartItemRepository = cartItemRepository;
		this.variantRepository = variantRepository;
		this.sellerProfileRepository = sellerProfileRepository;
		this.userRepository = userRepository;
		this.addressService = addressService;
		this.inventoryService = inventoryService;
		this.notificationService = notificationService;
		this.currentUser = currentUser;
		this.deliveryCharge = deliveryCharge.setScale(2, RoundingMode.HALF_UP);
	}

	@Transactional
	public OrderResponse placeOrder(PlaceOrderRequest request) {
		UUID userId = currentUser.id();
		UserAddress address = addressService.requireOwned(request.addressId(), userId);

		// Snapshot shipping address values before any bulk update clears the persistence context.
		AddressSnapshotResponse shipSnap = new AddressSnapshotResponse(
				address.getFullName(),
				address.getPhone(),
				address.getLine1(),
				address.getLine2(),
				address.getCity(),
				address.getState(),
				address.getPostalCode(),
				address.getCountry()
		);

		Cart cart = cartRepository.findByUserId(userId)
				.orElseThrow(() -> new BusinessRuleException("EMPTY_CART", "Cart is empty"));
		UUID cartId = cart.getId();
		List<CartItem> cartItems = cartItemRepository.findDetailedByCartId(cartId);
		if (cartItems.isEmpty()) {
			throw new BusinessRuleException("EMPTY_CART", "Cart is empty");
		}

		// Snapshot all line data from DB and re-validate active status (ignoring any client prices).
		List<LineSnapshot> snapshots = new ArrayList<>(cartItems.size());
		for (CartItem ci : cartItems) {
			ProductVariant v = ci.getVariant();
			if (!v.isActive() || v.getProduct().getStatus() != ProductStatus.ACTIVE) {
				throw new ConflictException("PRODUCT_UNAVAILABLE", "Product '" + v.getProduct().getTitle() + "' is unavailable");
			}
			BigDecimal unitPrice = v.getPrice().setScale(2, RoundingMode.HALF_UP);
			BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(ci.getQuantity())).setScale(2, RoundingMode.HALF_UP);
			snapshots.add(new LineSnapshot(
					v.getId(),
					v.getProduct().getSellerProfile().getId(),
					v.getProduct().getTitle(),
					v.getTitle(),
					v.getSku(),
					unitPrice,
					ci.getQuantity(),
					lineTotal
			));
		}

		String orderNumber = generateOrderNumber();
		Instant expiry = Instant.now().plus(RESERVATION_TTL);

		// Reserve stock FIRST (tryReserve clears persistence context); any failure rolls back entire order as 409.
		Map<UUID, UUID> reservationByVariant = new LinkedHashMap<>();
		for (LineSnapshot line : snapshots) {
			try {
				UUID reservationId = inventoryService.reserve(line.variantId(), line.quantity(), orderNumber, expiry);
				reservationByVariant.put(line.variantId(), reservationId);
			} catch (BusinessRuleException ex) {
				if ("INSUFFICIENT_STOCK".equals(ex.getCode())) {
					throw new ConflictException("INSUFFICIENT_STOCK", "Insufficient stock for SKU " + line.sku());
				}
				throw ex;
			}
		}

		// Group snapshots by seller and compute totals server-side.
		Map<UUID, List<LineSnapshot>> bySeller = new LinkedHashMap<>();
		BigDecimal subtotal = BigDecimal.ZERO;
		for (LineSnapshot line : snapshots) {
			bySeller.computeIfAbsent(line.sellerProfileId(), k -> new ArrayList<>()).add(line);
			subtotal = subtotal.add(line.lineTotal());
		}
		subtotal = subtotal.setScale(2, RoundingMode.HALF_UP);
		BigDecimal total = subtotal.add(deliveryCharge).setScale(2, RoundingMode.HALF_UP);

		Order order = new Order();
		order.setOrderNumber(orderNumber);
		order.setCustomer(userRepository.getReferenceById(userId));
		order.setShipFullName(shipSnap.fullName());
		order.setShipPhone(shipSnap.phone());
		order.setShipLine1(shipSnap.line1());
		order.setShipLine2(shipSnap.line2());
		order.setShipCity(shipSnap.city());
		order.setShipState(shipSnap.state());
		order.setShipPostalCode(shipSnap.postalCode());
		order.setShipCountry(shipSnap.country());
		order.setSubtotal(subtotal);
		order.setDeliveryCharge(deliveryCharge);
		order.setTotal(total);
		order.setStatus(OrderStatus.PENDING_PAYMENT);
		Order savedOrder = orderRepository.save(order);

		for (Map.Entry<UUID, List<LineSnapshot>> entry : bySeller.entrySet()) {
			List<LineSnapshot> sellerLines = entry.getValue();
			BigDecimal sellerSubtotal = sellerLines.stream()
					.map(LineSnapshot::lineTotal)
					.reduce(BigDecimal.ZERO, BigDecimal::add)
					.setScale(2, RoundingMode.HALF_UP);

			SellerOrder so = new SellerOrder();
			so.setOrder(savedOrder);
			so.setSellerProfile(sellerProfileRepository.getReferenceById(entry.getKey()));
			so.setSubtotal(sellerSubtotal);
			so.setStatus(SellerOrderStatus.PENDING);
			SellerOrder savedSellerOrder = sellerOrderRepository.save(so);

			for (LineSnapshot line : sellerLines) {
				OrderItem item = new OrderItem();
				item.setSellerOrder(savedSellerOrder);
				item.setVariant(variantRepository.getReferenceById(line.variantId()));
				item.setReservationId(reservationByVariant.get(line.variantId()));
				item.setProductTitle(line.productTitle());
				item.setVariantTitle(line.variantTitle());
				item.setSku(line.sku());
				item.setUnitPrice(line.unitPrice());
				item.setQuantity(line.quantity());
				item.setLineTotal(line.lineTotal());
				orderItemRepository.save(item);
			}
		}

		recordHistory(savedOrder, null, OrderStatus.PENDING_PAYMENT, "Order created", userId);
		cartItemRepository.deleteByCartId(cartId);

		return buildOrderResponse(savedOrder);
	}

	@Transactional(readOnly = true)
	public Page<OrderResponse> listCustomerOrders(Pageable pageable) {
		return orderRepository.findByCustomerIdOrderByCreatedAtDesc(currentUser.id(), pageable)
				.map(this::buildOrderResponse);
	}

	@Transactional(readOnly = true)
	public OrderResponse getCustomerOrder(UUID orderId) {
		Order order = orderRepository.findByIdAndCustomerId(orderId, currentUser.id())
				.orElseThrow(() -> new ResourceNotFoundException("Order not found"));
		return buildOrderResponse(order);
	}

	@Transactional
	public OrderResponse cancelOrder(UUID orderId, String reason) {
		UUID userId = currentUser.id();
		Order order = orderRepository.findByIdAndCustomerIdForUpdate(orderId, userId)
				.orElseThrow(() -> new ResourceNotFoundException("Order not found"));
		if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
			throw new ConflictException("ORDER_NOT_CANCELLABLE", "Order can only be cancelled while PENDING_PAYMENT");
		}

		List<SellerOrder> sellerOrders = sellerOrderRepository.findWithSellerByOrderId(order.getId());
		List<UUID> sellerOrderIds = sellerOrders.stream().map(SellerOrder::getId).toList();
		List<UUID> reservationIds = sellerOrderIds.isEmpty()
				? List.of()
				: orderItemRepository.findBySellerOrderIdInOrderByCreatedAtAsc(sellerOrderIds).stream()
						.map(OrderItem::getReservationId)
						.filter(id -> id != null)
						.toList();

		for (SellerOrder so : sellerOrders) {
			so.setStatus(SellerOrderStatus.CANCELLED);
			sellerOrderRepository.save(so);
		}
		order.setStatus(OrderStatus.CANCELLED);
		orderRepository.save(order);
		recordHistory(order, OrderStatus.PENDING_PAYMENT, OrderStatus.CANCELLED,
				reason == null || reason.isBlank() ? "Cancelled by customer" : reason.trim(), userId);

		// Release reservations after updating order rows (releaseReserved uses clearAutomatically=true).
		for (UUID reservationId : reservationIds) {
			inventoryService.release(reservationId);
		}

		Order refreshed = orderRepository.findById(orderId)
				.orElseThrow(() -> new ResourceNotFoundException("Order not found"));
		return buildOrderResponse(refreshed);
	}

	@Transactional(readOnly = true)
	public Page<SellerSubOrderResponse> listSellerOrders(Pageable pageable) {
		SellerProfile seller = sellerProfileRepository.findByUserId(currentUser.id())
				.orElseThrow(() -> new ResourceNotFoundException("Seller profile not found"));
		if (seller.getStatus() != SellerStatus.APPROVED) {
			throw new AccessDeniedException("Seller account is not approved");
		}

		Page<SellerOrder> page = sellerOrderRepository.findVisibleForSeller(
				seller.getId(), SellerOrderStatus.PENDING, pageable
		);
		List<UUID> soIds = page.getContent().stream().map(SellerOrder::getId).toList();
		Map<UUID, List<OrderItemResponse>> itemsBySo = loadItemsBySellerOrder(soIds);

		return page.map(so -> {
			Order o = so.getOrder();
			return new SellerSubOrderResponse(
					so.getId(),
					o.getId(),
					o.getOrderNumber(),
					so.getStatus(),
					so.getSubtotal(),
					toAddressSnapshot(o),
					so.getCreatedAt(),
					itemsBySo.getOrDefault(so.getId(), List.of())
			);
		});
	}

	/**
	 * Internal idempotent confirmation method for Phase 7B (payment verification / webhook).
	 */
	@Transactional
	public void confirmOrder(UUID orderId) {
		Order order = orderRepository.findByIdForUpdate(orderId)
				.orElseThrow(() -> new ResourceNotFoundException("Order not found"));
		if (order.getStatus() == OrderStatus.CONFIRMED) {
			return; // Idempotent no-op
		}
		if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
			throw new ConflictException("INVALID_ORDER_STATE", "Order cannot be confirmed from status " + order.getStatus());
		}

		List<SellerOrder> sellerOrders = sellerOrderRepository.findWithSellerByOrderId(order.getId());
		List<UUID> sellerOrderIds = sellerOrders.stream().map(SellerOrder::getId).toList();
		List<UUID> reservationIds = sellerOrderIds.isEmpty()
				? List.of()
				: orderItemRepository.findBySellerOrderIdInOrderByCreatedAtAsc(sellerOrderIds).stream()
						.map(OrderItem::getReservationId)
						.filter(id -> id != null)
						.toList();

		List<UUID> sellerUserIds = sellerOrders.stream()
				.map(so -> so.getSellerProfile().getUser().getId())
				.distinct()
				.toList();
		UUID customerId = order.getCustomer().getId();
		String orderNumber = order.getOrderNumber();

		for (SellerOrder so : sellerOrders) {
			so.setStatus(SellerOrderStatus.CONFIRMED);
			sellerOrderRepository.save(so);
		}
		order.setStatus(OrderStatus.CONFIRMED);
		orderRepository.save(order);
		recordHistory(order, OrderStatus.PENDING_PAYMENT, OrderStatus.CONFIRMED, "Payment verified", null);

		// Convert reservations after updating order rows (confirmReservedSale uses clearAutomatically=true).
		for (UUID reservationId : reservationIds) {
			inventoryService.confirmSale(reservationId);
		}

		notificationService.notify(
				customerId,
				"Order confirmed",
				"Your order " + orderNumber + " has been confirmed.",
				"ORDER_CONFIRMED"
		);
		for (UUID sellerUserId : sellerUserIds) {
			notificationService.notify(
					sellerUserId,
					"New order confirmed",
					"You have a confirmed sub-order under " + orderNumber + ".",
					"NEW_ORDER_CONFIRMED"
			);
		}
	}

	@Transactional(readOnly = true)
	public Page<OrderResponse> listAdminOrders(OrderStatus status, Pageable pageable) {
		Page<Order> page = status == null
				? orderRepository.findAllByOrderByCreatedAtDesc(pageable)
				: orderRepository.findByStatusOrderByCreatedAtDesc(status, pageable);
		return page.map(this::buildOrderResponse);
	}

	@Transactional(readOnly = true)
	public OrderResponse getAdminOrder(UUID orderId) {
		Order order = orderRepository.findById(orderId)
				.orElseThrow(() -> new ResourceNotFoundException("Order not found"));
		return buildOrderResponse(order);
	}

	@Transactional
	public void cancelExpiredOrder(UUID orderId) {
		Order order = orderRepository.findByIdForUpdate(orderId).orElse(null);
		if (order == null || order.getStatus() != OrderStatus.PENDING_PAYMENT) {
			return;
		}
		List<SellerOrder> sellerOrders = sellerOrderRepository.findWithSellerByOrderId(order.getId());
		List<UUID> sellerOrderIds = sellerOrders.stream().map(SellerOrder::getId).toList();
		List<UUID> reservationIds = sellerOrderIds.isEmpty()
				? List.of()
				: orderItemRepository.findBySellerOrderIdInOrderByCreatedAtAsc(sellerOrderIds).stream()
						.map(OrderItem::getReservationId)
						.filter(id -> id != null)
						.toList();

		for (SellerOrder so : sellerOrders) {
			so.setStatus(SellerOrderStatus.CANCELLED);
			sellerOrderRepository.save(so);
		}
		order.setStatus(OrderStatus.CANCELLED);
		orderRepository.save(order);
		recordHistory(order, OrderStatus.PENDING_PAYMENT, OrderStatus.CANCELLED, "Reservation expired", null);

		for (UUID reservationId : reservationIds) {
			inventoryService.expireReservation(reservationId);
		}
	}

	@Transactional(readOnly = true)
	public List<UUID> getOrderReservationIds(UUID orderId) {
		List<SellerOrder> sellerOrders = sellerOrderRepository.findWithSellerByOrderId(orderId);
		List<UUID> sellerOrderIds = sellerOrders.stream().map(SellerOrder::getId).toList();
		if (sellerOrderIds.isEmpty()) {
			return List.of();
		}
		return orderItemRepository.findBySellerOrderIdInOrderByCreatedAtAsc(sellerOrderIds).stream()
				.map(OrderItem::getReservationId)
				.filter(id -> id != null)
				.toList();
	}

	private OrderResponse buildOrderResponse(Order order) {
		List<SellerOrder> sellerOrders = sellerOrderRepository.findWithSellerByOrderId(order.getId());
		List<UUID> soIds = sellerOrders.stream().map(SellerOrder::getId).toList();
		Map<UUID, List<OrderItemResponse>> itemsBySo = loadItemsBySellerOrder(soIds);

		List<SellerOrderGroupResponse> groups = sellerOrders.stream()
				.map(so -> new SellerOrderGroupResponse(
						so.getId(),
						so.getSellerProfile().getId(),
						so.getSellerProfile().getStoreName(),
						so.getSubtotal(),
						so.getStatus(),
						so.getCreatedAt(),
						itemsBySo.getOrDefault(so.getId(), List.of())
				))
				.toList();

		return new OrderResponse(
				order.getId(),
				order.getOrderNumber(),
				order.getStatus(),
				toAddressSnapshot(order),
				order.getSubtotal(),
				order.getDeliveryCharge(),
				order.getTotal(),
				order.getCreatedAt(),
				order.getUpdatedAt(),
				groups
		);
	}

	private Map<UUID, List<OrderItemResponse>> loadItemsBySellerOrder(List<UUID> sellerOrderIds) {
		if (sellerOrderIds.isEmpty()) {
			return Map.of();
		}
		return orderItemRepository.findBySellerOrderIdInOrderByCreatedAtAsc(sellerOrderIds).stream()
				.collect(Collectors.groupingBy(
						item -> item.getSellerOrder().getId(),
						LinkedHashMap::new,
						Collectors.mapping(
								item -> new OrderItemResponse(
										item.getId(),
										item.getVariant().getId(),
										item.getProductTitle(),
										item.getVariantTitle(),
										item.getSku(),
										item.getUnitPrice(),
										item.getQuantity(),
										item.getLineTotal()
								),
								Collectors.toList()
						)
				));
	}

	private void recordHistory(Order order, OrderStatus from, OrderStatus to, String reason, UUID changedByUserId) {
		OrderStatusHistory history = new OrderStatusHistory();
		history.setOrder(order);
		history.setFromStatus(from);
		history.setToStatus(to);
		history.setReason(reason);
		if (changedByUserId != null) {
			history.setChangedBy(userRepository.getReferenceById(changedByUserId));
		}
		historyRepository.save(history);
	}

	private static AddressSnapshotResponse toAddressSnapshot(Order o) {
		return new AddressSnapshotResponse(
				o.getShipFullName(),
				o.getShipPhone(),
				o.getShipLine1(),
				o.getShipLine2(),
				o.getShipCity(),
				o.getShipState(),
				o.getShipPostalCode(),
				o.getShipCountry()
		);
	}

	private static String generateOrderNumber() {
		String datePart = ORDER_DATE_FMT.format(Instant.now());
		int randomPart = 100000 + SECURE_RANDOM.nextInt(900000);
		return "ORD-" + datePart + "-" + randomPart;
	}

	private record LineSnapshot(
			UUID variantId,
			UUID sellerProfileId,
			String productTitle,
			String variantTitle,
			String sku,
			BigDecimal unitPrice,
			int quantity,
			BigDecimal lineTotal
	) {
	}
}
