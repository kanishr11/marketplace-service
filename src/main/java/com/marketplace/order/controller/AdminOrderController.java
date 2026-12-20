package com.marketplace.order.controller;

import com.marketplace.order.dto.OrderResponse;
import com.marketplace.order.entity.OrderStatus;
import com.marketplace.order.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Admin Orders", description = "Admin order search and inspection")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasRole('ADMIN')")
@RestController
@RequestMapping("/api/v1/admin/orders")
public class AdminOrderController {

	private final OrderService orderService;

	public AdminOrderController(OrderService orderService) {
		this.orderService = orderService;
	}

	@Operation(summary = "List orders (paginated, optional status filter)")
	@GetMapping
	public ResponseEntity<Page<OrderResponse>> listOrders(
			@RequestParam(required = false) OrderStatus status,
			@PageableDefault(size = 20) Pageable pageable
	) {
		return ResponseEntity.ok(orderService.listAdminOrders(status, pageable));
	}

	@Operation(summary = "Get a single order detail")
	@GetMapping("/{id}")
	public ResponseEntity<OrderResponse> getOrder(@PathVariable UUID id) {
		return ResponseEntity.ok(orderService.getAdminOrder(id));
	}
}
