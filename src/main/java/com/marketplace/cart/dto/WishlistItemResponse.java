package com.marketplace.cart.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record WishlistItemResponse(
		UUID id,
		UUID variantId,
		UUID productId,
		String productTitle,
		String variantTitle,
		String sku,
		BigDecimal unitPrice,
		boolean available,
		Instant createdAt
) {
}
