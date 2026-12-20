package com.marketplace.logistics.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RejectSellerOrderRequest(
		@NotBlank(message = "Rejection reason is required")
		@Size(max = 500)
		String reason
) {
}
