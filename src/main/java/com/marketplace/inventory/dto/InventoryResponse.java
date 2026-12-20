package com.marketplace.inventory.dto;

import java.time.Instant;
import java.util.UUID;

public record InventoryResponse(
		UUID variantId,
		String sku,
		String variantTitle,
		UUID productId,
		String productTitle,
		int quantityOnHand,
		int quantityReserved,
		int availableQuantity,
		int lowStockThreshold,
		boolean lowStock,
		Instant updatedAt
) {
}
