package com.marketplace.order.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record OrderItemResponse(
		UUID id,
		UUID variantId,
		String productTitle,
		String variantTitle,
		String sku,
		BigDecimal unitPrice,
		int quantity,
		BigDecimal lineTotal
) {
}
