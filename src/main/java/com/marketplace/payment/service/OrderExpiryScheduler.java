package com.marketplace.payment.service;

import com.marketplace.order.entity.OrderStatus;
import com.marketplace.order.repository.OrderRepository;
import com.marketplace.order.service.OrderService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class OrderExpiryScheduler {

	private final OrderRepository orderRepository;
	private final OrderService orderService;

	public OrderExpiryScheduler(OrderRepository orderRepository, OrderService orderService) {
		this.orderRepository = orderRepository;
		this.orderService = orderService;
	}

	@Scheduled(fixedDelay = 60_000)
	public void cancelExpiredPendingOrders() {
		List<UUID> expiredOrderIds = orderRepository.findExpiredPendingOrderIds(OrderStatus.PENDING_PAYMENT, Instant.now());
		for (UUID orderId : expiredOrderIds) {
			try {
				orderService.cancelExpiredOrder(orderId);
				log.info("Cancelled expired PENDING_PAYMENT order {}", orderId);
			} catch (Exception ex) {
				log.error("Failed to cancel expired order {}", orderId, ex);
			}
		}
	}
}
