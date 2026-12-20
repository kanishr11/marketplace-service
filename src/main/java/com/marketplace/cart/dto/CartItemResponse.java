package com.marketplace.cart.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record CartItemResponse(
		UUID id,
		UUID variantId,
		UUID productId,
		UUID sellerProfileId,
		String sellerStoreName,
		String productTitle,
		String variantTitle,
		String sku,
		int quantity,
		BigDecimal unitPrice,
		BigDecimal lineTotal,
		int availableStock,
		boolean available,
		String unavailableReason
) {
}
