package com.marketplace.catalogue.dto;

import com.marketplace.common.validation.AllowedStorageUrl;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateProductImageRequest(
		@NotBlank @Size(max = 500) @AllowedStorageUrl String imageUrl,
		@Size(max = 200) String altText,
		@Min(0) int sortOrder,
		boolean primary
) {
}
