package com.marketplace.category.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateBrandRequest(
		@NotBlank @Size(max = 120) String name
) {
}
