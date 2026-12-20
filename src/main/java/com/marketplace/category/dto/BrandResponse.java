package com.marketplace.category.dto;

import java.util.UUID;

public record BrandResponse(
		UUID id,
		String name,
		String slug,
		boolean active
) {
}
