package com.marketplace.logistics.controller;

import com.marketplace.logistics.dto.DeliverOrderRequest;
import com.marketplace.logistics.dto.RejectSellerOrderRequest;
import com.marketplace.logistics.dto.ShipOrderRequest;
import com.marketplace.logistics.service.FulfilmentService;
import com.marketplace.order.dto.SellerSubOrderResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Seller Fulfilment", description = "Accept, reject, pack, ship, and deliver seller sub-orders")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasRole('SELLER')")
@RestController
@RequestMapping("/api/v1/seller/orders")
public class SellerFulfilmentController {

	private final FulfilmentService fulfilmentService;

	public SellerFulfilmentController(FulfilmentService fulfilmentService) {
		this.fulfilmentService = fulfilmentService;
	}

	@Operation(summary = "Get own seller sub-order detail with items")
	@GetMapping("/{id}")
	public ResponseEntity<SellerSubOrderResponse> getDetail(@PathVariable UUID id) {
		return ResponseEntity.ok(fulfilmentService.getSellerOrderDetail(id));
	}

	@Operation(summary = "Accept a confirmed seller sub-order")
	@PostMapping("/{id}/accept")
	public ResponseEntity<SellerSubOrderResponse> accept(@PathVariable UUID id) {
		return ResponseEntity.ok(fulfilmentService.accept(id));
	}

	@Operation(summary = "Reject a seller sub-order, restore stock, and mark items refund pending")
	@PostMapping("/{id}/reject")
	public ResponseEntity<SellerSubOrderResponse> reject(
			@PathVariable UUID id,
			@Valid @RequestBody RejectSellerOrderRequest request
	) {
		return ResponseEntity.ok(fulfilmentService.reject(id, request.reason()));
	}

	@Operation(summary = "Mark an accepted seller sub-order as packed")
	@PostMapping("/{id}/pack")
	public ResponseEntity<SellerSubOrderResponse> pack(@PathVariable UUID id) {
		return ResponseEntity.ok(fulfilmentService.pack(id));
	}

	@Operation(summary = "Ship a packed seller sub-order and create shipment tracking")
	@PostMapping("/{id}/ship")
	public ResponseEntity<SellerSubOrderResponse> ship(
			@PathVariable UUID id,
			@Valid @RequestBody ShipOrderRequest request
	) {
		return ResponseEntity.ok(fulfilmentService.ship(id, request));
	}

	@Operation(summary = "Mark a shipped seller sub-order as delivered")
	@PostMapping("/{id}/deliver")
	public ResponseEntity<SellerSubOrderResponse> deliver(
			@PathVariable UUID id,
			@Valid @RequestBody(required = false) DeliverOrderRequest request
	) {
		String note = request == null ? null : request.note();
		return ResponseEntity.ok(fulfilmentService.deliver(id, note));
	}
}
