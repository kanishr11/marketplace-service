package com.marketplace.catalogue.dto;

import com.marketplace.catalogue.entity.ProductStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ProductDetailResponse(
		UUID id,
		UUID sellerProfileId,
		UUID categoryId,
		UUID brandId,
		String title,
		String slug,
		String description,
		ProductStatus status,
		Instant createdAt,
		Instant updatedAt,
		List<ProductVariantResponse> variants,
		List<ProductImageResponse> images
) {
}
