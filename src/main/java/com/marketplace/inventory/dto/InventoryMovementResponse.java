package com.marketplace.inventory.dto;

import com.marketplace.inventory.entity.MovementType;
import java.time.Instant;
import java.util.UUID;

public record InventoryMovementResponse(
		UUID id,
		UUID variantId,
		MovementType type,
		int quantityChange,
		String reference,
		UUID createdBy,
		Instant createdAt
) {
}
