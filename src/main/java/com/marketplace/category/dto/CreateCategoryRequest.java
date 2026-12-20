package com.marketplace.category.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreateCategoryRequest(
		UUID parentId,
		@NotBlank @Size(max = 120) String name,
		@Size(max = 1000) String description
) {
}
