package com.marketplace.catalogue.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.Map;

public record CreateVariantRequest(
		@NotBlank @Size(max = 80) String sku,
		@NotBlank @Size(max = 150) String title,
		@NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal price,
		@DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal mrp,
		Map<String, Object> attributes
) {
}
