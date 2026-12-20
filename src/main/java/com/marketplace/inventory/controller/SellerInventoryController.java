package com.marketplace.inventory.controller;

import com.marketplace.inventory.dto.InventoryMovementResponse;
import com.marketplace.inventory.dto.InventoryResponse;
import com.marketplace.inventory.dto.SetStockRequest;
import com.marketplace.inventory.service.InventoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Seller Inventory", description = "Seller stock management, movements, and low-stock alerts")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasRole('SELLER')")
@RestController
@RequestMapping("/api/v1/seller/inventory")
public class SellerInventoryController {

	private final InventoryService inventoryService;

	public SellerInventoryController(InventoryService inventoryService) {
		this.inventoryService = inventoryService;
	}

	@Operation(summary = "Set stock quantity for own product variant")
	@PutMapping("/{variantId}")
	public ResponseEntity<InventoryResponse> setStock(
			@PathVariable UUID variantId,
			@Valid @RequestBody SetStockRequest request
	) {
		return ResponseEntity.ok(inventoryService.setStock(variantId, request));
	}

	@Operation(summary = "List own product variants with stock")
	@GetMapping
	public ResponseEntity<Page<InventoryResponse>> listInventory(@PageableDefault(size = 20) Pageable pageable) {
		return ResponseEntity.ok(inventoryService.listOwnInventory(pageable));
	}

	@Operation(summary = "Get stock movement history for own product variant")
	@GetMapping("/{variantId}/movements")
	public ResponseEntity<List<InventoryMovementResponse>> getMovements(@PathVariable UUID variantId) {
		return ResponseEntity.ok(inventoryService.getMovements(variantId));
	}

	@Operation(summary = "List own variants at or below low-stock threshold")
	@GetMapping("/low-stock")
	public ResponseEntity<List<InventoryResponse>> listLowStock() {
		return ResponseEntity.ok(inventoryService.listLowStock());
	}
}
