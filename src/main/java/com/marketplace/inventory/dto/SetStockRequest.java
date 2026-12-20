package com.marketplace.inventory.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SetStockRequest(
		@NotNull @Min(0) Integer quantityOnHand,
		@Min(0) Integer lowStockThreshold,
		@Size(max = 500) String reference
) {
}
