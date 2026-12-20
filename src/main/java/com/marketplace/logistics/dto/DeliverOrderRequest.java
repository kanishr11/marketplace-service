package com.marketplace.logistics.dto;

import jakarta.validation.constraints.Size;

public record DeliverOrderRequest(
		@Size(max = 500) String note
) {
}
