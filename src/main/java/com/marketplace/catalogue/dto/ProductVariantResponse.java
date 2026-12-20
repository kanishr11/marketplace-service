package com.marketplace.catalogue.dto;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

public record ProductVariantResponse(
		UUID id,
		String sku,
		String title,
		BigDecimal price,
		BigDecimal mrp,
		Map<String, Object> attributes,
		boolean active,
		int availableStock
) {
}
