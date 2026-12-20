package com.marketplace.catalogue.dto;

import java.util.UUID;

public record ProductImageResponse(
		UUID id,
		String imageUrl,
		String altText,
		int sortOrder,
		boolean primary
) {
}
