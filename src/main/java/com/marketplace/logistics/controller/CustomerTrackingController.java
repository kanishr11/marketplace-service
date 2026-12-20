package com.marketplace.logistics.controller;

import com.marketplace.logistics.dto.OrderTrackingResponse;
import com.marketplace.logistics.service.FulfilmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Order Tracking", description = "Customer shipment tracking per seller sub-order")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/customer/orders")
public class CustomerTrackingController {

	private final FulfilmentService fulfilmentService;

	public CustomerTrackingController(FulfilmentService fulfilmentService) {
		this.fulfilmentService = fulfilmentService;
	}

	@Operation(summary = "Get shipment and tracking events for own order")
	@GetMapping("/{id}/tracking")
	public ResponseEntity<OrderTrackingResponse> getTracking(@PathVariable UUID id) {
		return ResponseEntity.ok(fulfilmentService.getCustomerOrderTracking(id));
	}
}
