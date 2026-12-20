package com.marketplace.logistics.service;

import com.marketplace.common.exception.ConflictException;
import com.marketplace.common.exception.ResourceNotFoundException;
import com.marketplace.common.security.CurrentUser;
import com.marketplace.inventory.service.InventoryService;
import com.marketplace.logistics.dto.OrderTrackingResponse;
import com.marketplace.logistics.dto.ShipOrderRequest;
import com.marketplace.logistics.dto.ShipmentResponse;
import com.marketplace.logistics.dto.TrackingEventResponse;
import com.marketplace.logistics.entity.Shipment;
import com.marketplace.logistics.entity.ShipmentItem;
import com.marketplace.logistics.entity.ShipmentStatus;
import com.marketplace.logistics.entity.ShipmentTrackingEvent;
import com.marketplace.logistics.repository.ShipmentItemRepository;
import com.marketplace.logistics.repository.ShipmentRepository;
import com.marketplace.logistics.repository.ShipmentTrackingEventRepository;
import com.marketplace.notification.service.NotificationService;
import com.marketplace.order.dto.AddressSnapshotResponse;
import com.marketplace.order.dto.OrderItemResponse;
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
import com.marketplace.user.repository.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FulfilmentService {

	private static final Set<SellerOrderStatus> REJECTABLE = Set.of(
			SellerOrderStatus.CONFIRMED,
			SellerOrderStatus.ACCEPTED,
			SellerOrderStatus.PACKED
	);

	private final SellerOrderRepository sellerOrderRepository;
	private final OrderRepository orderRepository;
	private final OrderItemRepository orderItemRepository;
	private final OrderStatusHistoryRepository historyRepository;
	private final SellerProfileRepository sellerProfileRepository;
	private final ShipmentRepository shipmentRepository;
	private final ShipmentItemRepository shipmentItemRepository;
	private final ShipmentTrackingEventRepository trackingEventRepository;
	private final InventoryService inventoryService;
	private final NotificationService notificationService;
	private final UserRepository userRepository;
	private final CurrentUser currentUser;

	public FulfilmentService(
			SellerOrderRepository sellerOrderRepository,
			OrderRepository orderRepository,
			OrderItemRepository orderItemRepository,
			OrderStatusHistoryRepository historyRepository,
			SellerProfileRepository sellerProfileRepository,
			ShipmentRepository shipmentRepository,
			ShipmentItemRepository shipmentItemRepository,
			ShipmentTrackingEventRepository trackingEventRepository,
			InventoryService inventoryService,
			NotificationService notificationService,
			UserRepository userRepository,
			CurrentUser currentUser
	) {
		this.sellerOrderRepository = sellerOrderRepository;
		this.orderRepository = orderRepository;
		this.orderItemRepository = orderItemRepository;
		this.historyRepository = historyRepository;
		this.sellerProfileRepository = sellerProfileRepository;
		this.shipmentRepository = shipmentRepository;
		this.shipmentItemRepository = shipmentItemRepository;
		this.trackingEventRepository = trackingEventRepository;
		this.inventoryService = inventoryService;
		this.notificationService = notificationService;
		this.userRepository = userRepository;
		this.currentUser = currentUser;
	}

	@Transactional(readOnly = true)
	public SellerSubOrderResponse getSellerOrderDetail(UUID sellerOrderId) {
		SellerProfile seller = requireApprovedSeller();
		SellerOrder so = sellerOrderRepository.findByIdAndSellerProfileIdForUpdate(sellerOrderId, seller.getId())
				.orElseThrow(() -> new ResourceNotFoundException("Seller order not found"));
		if (so.getStatus() == SellerOrderStatus.PENDING) {
			throw new ResourceNotFoundException("Seller order not found");
		}
		return toSubOrderResponse(so);
	}

	@Transactional
	public SellerSubOrderResponse accept(UUID sellerOrderId) {
		SellerProfile seller = requireApprovedSeller();
		SellerOrder so = requireOwnedForUpdate(sellerOrderId, seller.getId());
		requireStatus(so, SellerOrderStatus.CONFIRMED, "accept");

		so.setStatus(SellerOrderStatus.ACCEPTED);
		sellerOrderRepository.save(so);
		recordHistory(so.getOrder(), so.getOrder().getStatus(), so.getOrder().getStatus(),
				"Seller accepted sub-order " + so.getId(), currentUser.id());
		return toSubOrderResponse(so);
	}

	@Transactional
	public SellerSubOrderResponse reject(UUID sellerOrderId, String reason) {
		UUID actorId = currentUser.id();
		SellerProfile seller = requireApprovedSeller();
		SellerOrder so = requireOwnedForUpdate(sellerOrderId, seller.getId());
		if (!REJECTABLE.contains(so.getStatus())) {
			throw new ConflictException("INVALID_STATUS_TRANSITION",
					"Cannot reject seller order in status " + so.getStatus());
		}

		Order order = so.getOrder();
		UUID customerId = order.getCustomer().getId();
		String orderNumber = order.getOrderNumber();
		UUID orderId = order.getId();
		String trimmedReason = reason.trim();

		List<OrderItem> items = orderItemRepository.findBySellerOrderIdOrderByCreatedAtAsc(so.getId());
		List<RestockInstruction> toRestock = items.stream()
				.map(item -> {
					item.setRefundPending(true);
					orderItemRepository.save(item);
					return new RestockInstruction(item.getVariant().getId(), item.getQuantity());
				})
				.toList();

		so.setStatus(SellerOrderStatus.CANCELLED);
		sellerOrderRepository.save(so);
		recomputeParentOrderStatus(order, "Seller rejected sub-order: " + trimmedReason, actorId);

		// Restore stock after updating order rows (restock uses clearAutomatically=true).
		for (RestockInstruction inst : toRestock) {
			inventoryService.restockRejectedItem(inst.variantId(), inst.qty(), "seller_reject:" + orderNumber, actorId);
		}

		notificationService.notify(
				customerId,
				"Item cancelled by seller",
				"Part of order " + orderNumber + " was cancelled by the seller. Refund is pending.",
				"ORDER_REJECTED"
		);

		SellerOrder refreshed = sellerOrderRepository.findByIdAndSellerProfileIdForUpdate(sellerOrderId, seller.getId())
				.orElseThrow(() -> new ResourceNotFoundException("Seller order not found"));
		return toSubOrderResponse(refreshed);
	}

	@Transactional
	public SellerSubOrderResponse pack(UUID sellerOrderId) {
		SellerProfile seller = requireApprovedSeller();
		SellerOrder so = requireOwnedForUpdate(sellerOrderId, seller.getId());
		requireStatus(so, SellerOrderStatus.ACCEPTED, "pack");

		so.setStatus(SellerOrderStatus.PACKED);
		sellerOrderRepository.save(so);
		recordHistory(so.getOrder(), so.getOrder().getStatus(), so.getOrder().getStatus(),
				"Seller packed sub-order " + so.getId(), currentUser.id());
		return toSubOrderResponse(so);
	}

	@Transactional
	public SellerSubOrderResponse ship(UUID sellerOrderId, ShipOrderRequest request) {
		UUID actorId = currentUser.id();
		SellerProfile seller = requireApprovedSeller();
		SellerOrder so = requireOwnedForUpdate(sellerOrderId, seller.getId());
		requireStatus(so, SellerOrderStatus.PACKED, "ship");

		Instant now = Instant.now();
		Shipment shipment = new Shipment();
		shipment.setSellerOrder(so);
		shipment.setCarrier(request.carrier().trim());
		shipment.setTrackingNumber(request.trackingNumber().trim());
		shipment.setStatus(ShipmentStatus.SHIPPED);
		shipment.setShippedAt(now);
		Shipment savedShipment = shipmentRepository.save(shipment);

		List<OrderItem> items = orderItemRepository.findBySellerOrderIdOrderByCreatedAtAsc(so.getId());
		for (OrderItem item : items) {
			ShipmentItem si = new ShipmentItem();
			si.setShipment(savedShipment);
			si.setOrderItem(item);
			si.setQuantity(item.getQuantity());
			shipmentItemRepository.save(si);
		}
		addTrackingEvent(savedShipment, ShipmentStatus.SHIPPED.name(), "Shipped via " + savedShipment.getCarrier());

		so.setStatus(SellerOrderStatus.SHIPPED);
		sellerOrderRepository.save(so);
		recomputeParentOrderStatus(so.getOrder(), "Sub-order shipped (" + savedShipment.getTrackingNumber() + ")", actorId);

		notificationService.notify(
				so.getOrder().getCustomer().getId(),
				"Order shipped",
				"Items in order " + so.getOrder().getOrderNumber() + " have been shipped.",
				"ORDER_SHIPPED"
		);
		return toSubOrderResponse(so);
	}

	@Transactional
	public SellerSubOrderResponse deliver(UUID sellerOrderId, String note) {
		UUID actorId = currentUser.id();
		SellerProfile seller = requireApprovedSeller();
		SellerOrder so = requireOwnedForUpdate(sellerOrderId, seller.getId());
		requireStatus(so, SellerOrderStatus.SHIPPED, "deliver");

		Instant now = Instant.now();
		Shipment shipment = shipmentRepository.findFirstBySellerOrderIdOrderByCreatedAtDesc(so.getId())
				.orElseThrow(() -> new ConflictException("SHIPMENT_NOT_FOUND", "No shipment found for sub-order"));
		shipment.setStatus(ShipmentStatus.DELIVERED);
		shipment.setDeliveredAt(now);
		shipmentRepository.save(shipment);

		String eventNote = (note == null || note.isBlank()) ? "Delivered to customer" : note.trim();
		addTrackingEvent(shipment, ShipmentStatus.DELIVERED.name(), eventNote);

		so.setStatus(SellerOrderStatus.DELIVERED);
		sellerOrderRepository.save(so);
		recomputeParentOrderStatus(so.getOrder(), "Sub-order delivered", actorId);

		notificationService.notify(
				so.getOrder().getCustomer().getId(),
				"Order delivered",
				"Items in order " + so.getOrder().getOrderNumber() + " have been delivered.",
				"ORDER_DELIVERED"
		);
		return toSubOrderResponse(so);
	}

	@Transactional(readOnly = true)
	public OrderTrackingResponse getCustomerOrderTracking(UUID orderId) {
		Order order = orderRepository.findByIdAndCustomerId(orderId, currentUser.id())
				.orElseThrow(() -> new ResourceNotFoundException("Order not found"));

		List<SellerOrder> sellerOrders = sellerOrderRepository.findWithSellerByOrderId(order.getId());
		List<UUID> soIds = sellerOrders.stream().map(SellerOrder::getId).toList();
		Map<UUID, String> storeNameBySo = sellerOrders.stream()
				.collect(Collectors.toMap(SellerOrder::getId, so -> so.getSellerProfile().getStoreName()));

		List<Shipment> shipments = soIds.isEmpty()
				? List.of()
				: shipmentRepository.findBySellerOrderIdInOrderByCreatedAtAsc(soIds);
		List<UUID> shipmentIds = shipments.stream().map(Shipment::getId).toList();
		Map<UUID, List<TrackingEventResponse>> eventsByShipment = shipmentIds.isEmpty()
				? Map.of()
				: trackingEventRepository.findByShipmentIdInOrderByCreatedAtAsc(shipmentIds).stream()
						.collect(Collectors.groupingBy(
								e -> e.getShipment().getId(),
								Collectors.mapping(
										e -> new TrackingEventResponse(e.getId(), e.getStatus(), e.getNote(), e.getCreatedAt()),
										Collectors.toList()
								)
						));

		List<ShipmentResponse> shipmentResponses = shipments.stream()
				.map(s -> new ShipmentResponse(
						s.getId(),
						s.getSellerOrder().getId(),
						storeNameBySo.get(s.getSellerOrder().getId()),
						s.getCarrier(),
						s.getTrackingNumber(),
						s.getStatus(),
						s.getShippedAt(),
						s.getDeliveredAt(),
						eventsByShipment.getOrDefault(s.getId(), List.of())
				))
				.toList();

		return new OrderTrackingResponse(order.getId(), order.getOrderNumber(), order.getStatus(), shipmentResponses);
	}

	private void recomputeParentOrderStatus(Order order, String reason, UUID actorId) {
		List<SellerOrder> all = sellerOrderRepository.findWithSellerByOrderId(order.getId());
		OrderStatus previous = order.getStatus();
		OrderStatus derived = deriveOrderStatus(all, previous);
		if (derived != previous) {
			order.setStatus(derived);
			orderRepository.save(order);
		}
		recordHistory(order, previous, derived, reason, actorId);
	}

	private static OrderStatus deriveOrderStatus(List<SellerOrder> sellerOrders, OrderStatus current) {
		if (sellerOrders.isEmpty()) {
			return current;
		}
		boolean allCancelled = sellerOrders.stream().allMatch(so -> so.getStatus() == SellerOrderStatus.CANCELLED);
		if (allCancelled) {
			return OrderStatus.CANCELLED;
		}
		List<SellerOrder> active = sellerOrders.stream()
				.filter(so -> so.getStatus() != SellerOrderStatus.CANCELLED)
				.toList();
		if (active.stream().allMatch(so -> so.getStatus() == SellerOrderStatus.DELIVERED)) {
			return OrderStatus.DELIVERED;
		}
		if (active.stream().allMatch(so -> so.getStatus() == SellerOrderStatus.SHIPPED || so.getStatus() == SellerOrderStatus.DELIVERED)) {
			return OrderStatus.SHIPPED;
		}
		if (active.stream().anyMatch(so -> so.getStatus() == SellerOrderStatus.SHIPPED || so.getStatus() == SellerOrderStatus.DELIVERED)) {
			return OrderStatus.PARTIALLY_SHIPPED;
		}
		return current;
	}

	private void addTrackingEvent(Shipment shipment, String status, String note) {
		ShipmentTrackingEvent event = new ShipmentTrackingEvent();
		event.setShipment(shipment);
		event.setStatus(status);
		event.setNote(note);
		trackingEventRepository.save(event);
	}

	private void recordHistory(Order order, OrderStatus from, OrderStatus to, String reason, UUID actorId) {
		OrderStatusHistory history = new OrderStatusHistory();
		history.setOrder(order);
		history.setFromStatus(from);
		history.setToStatus(to);
		history.setReason(reason);
		if (actorId != null) {
			history.setChangedBy(userRepository.getReferenceById(actorId));
		}
		historyRepository.save(history);
	}

	private SellerProfile requireApprovedSeller() {
		SellerProfile seller = sellerProfileRepository.findByUserId(currentUser.id())
				.orElseThrow(() -> new ResourceNotFoundException("Seller profile not found"));
		if (seller.getStatus() != SellerStatus.APPROVED) {
			throw new AccessDeniedException("Seller account is not approved");
		}
		return seller;
	}

	private SellerOrder requireOwnedForUpdate(UUID sellerOrderId, UUID sellerProfileId) {
		SellerOrder so = sellerOrderRepository.findByIdAndSellerProfileIdForUpdate(sellerOrderId, sellerProfileId)
				.orElseThrow(() -> new ResourceNotFoundException("Seller order not found"));
		if (so.getStatus() == SellerOrderStatus.PENDING) {
			throw new ConflictException("INVALID_STATUS_TRANSITION", "Unpaid sub-order cannot be fulfilled");
		}
		return so;
	}

	private static void requireStatus(SellerOrder so, SellerOrderStatus expected, String action) {
		if (so.getStatus() != expected) {
			throw new ConflictException(
					"INVALID_STATUS_TRANSITION",
					"Cannot " + action + " seller order in status " + so.getStatus() + "; expected " + expected
			);
		}
	}

	private SellerSubOrderResponse toSubOrderResponse(SellerOrder so) {
		Order o = so.getOrder();
		List<OrderItemResponse> items = orderItemRepository.findBySellerOrderIdOrderByCreatedAtAsc(so.getId()).stream()
				.map(i -> new OrderItemResponse(
						i.getId(), i.getVariant().getId(), i.getProductTitle(), i.getVariantTitle(),
						i.getSku(), i.getUnitPrice(), i.getQuantity(), i.getLineTotal()
				))
				.toList();
		AddressSnapshotResponse addr = new AddressSnapshotResponse(
				o.getShipFullName(), o.getShipPhone(), o.getShipLine1(), o.getShipLine2(),
				o.getShipCity(), o.getShipState(), o.getShipPostalCode(), o.getShipCountry()
		);
		return new SellerSubOrderResponse(
				so.getId(), o.getId(), o.getOrderNumber(), so.getStatus(),
				so.getSubtotal(), addr, so.getCreatedAt(), items
		);
	}

	private record RestockInstruction(UUID variantId, int qty) {
	}
}
