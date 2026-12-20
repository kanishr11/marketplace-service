package com.marketplace.order.controller;

import com.marketplace.order.dto.CancelOrderRequest;
import com.marketplace.order.dto.OrderResponse;
import com.marketplace.order.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Customer Orders", description = "View and cancel own orders")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/customer/orders")
public class CustomerOrderController {

	private final OrderService orderService;

	public CustomerOrderController(OrderService orderService) {
		this.orderService = orderService;
	}

	@Operation(summary = "List own orders (paginated)")
	@GetMapping
	public ResponseEntity<Page<OrderResponse>> listOrders(@PageableDefault(size = 20) Pageable pageable) {
		return ResponseEntity.ok(orderService.listCustomerOrders(pageable));
	}

	@Operation(summary = "Get an own order with items grouped by seller")
	@GetMapping("/{id}")
	public ResponseEntity<OrderResponse> getOrder(@PathVariable UUID id) {
		return ResponseEntity.ok(orderService.getCustomerOrder(id));
	}

	@Operation(summary = "Cancel an own order while PENDING_PAYMENT")
	@PostMapping("/{id}/cancel")
	public ResponseEntity<OrderResponse> cancelOrder(
			@PathVariable UUID id,
			@Valid @RequestBody(required = false) CancelOrderRequest request
	) {
		String reason = request == null ? null : request.reason();
		return ResponseEntity.ok(orderService.cancelOrder(id, reason));
	}
}
