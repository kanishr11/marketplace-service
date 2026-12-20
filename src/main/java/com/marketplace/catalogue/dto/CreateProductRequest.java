package com.marketplace.catalogue.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreateProductRequest(
		@NotNull UUID categoryId,
		UUID brandId,
		@NotBlank @Size(max = 200) String title,
		@Size(max = 5000) String description
) {
}
