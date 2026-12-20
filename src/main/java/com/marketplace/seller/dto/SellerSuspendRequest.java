package com.marketplace.seller.dto;

import jakarta.validation.constraints.Size;

public record SellerSuspendRequest(
		@Size(max = 500) String reason
) {
}
