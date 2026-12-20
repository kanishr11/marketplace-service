package com.marketplace.catalogue.dto;

import com.marketplace.catalogue.entity.ProductStatus;
import java.util.UUID;

public record ProductSummaryResponse(
		UUID id,
		UUID categoryId,
		UUID brandId,
		String title,
		String slug,
		ProductStatus status
) {
}
