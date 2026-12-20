package com.marketplace.order.controller;

import com.marketplace.order.dto.SellerSubOrderResponse;
import com.marketplace.order.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Seller Orders", description = "Seller sub-orders (confirmed/cancelled; pending payment orders hidden)")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasRole('SELLER')")
@RestController
@RequestMapping("/api/v1/seller/orders")
public class SellerOrderController {

	private final OrderService orderService;

	public SellerOrderController(OrderService orderService) {
		this.orderService = orderService;
	}

	@Operation(summary = "List own seller sub-orders (excludes PENDING unpaid orders)")
	@GetMapping
	public ResponseEntity<Page<SellerSubOrderResponse>> listSellerOrders(@PageableDefault(size = 20) Pageable pageable) {
		return ResponseEntity.ok(orderService.listSellerOrders(pageable));
	}
}
