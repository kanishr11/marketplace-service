package com.marketplace.order.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record PlaceOrderRequest(
		@NotNull UUID addressId
) {
}
