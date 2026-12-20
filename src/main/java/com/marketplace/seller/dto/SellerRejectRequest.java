package com.marketplace.seller.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SellerRejectRequest(
		@NotBlank(message = "Rejection reason is required")
		@Size(max = 500)
		String reason
) {
}
