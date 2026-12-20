package com.marketplace.cart.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record CheckoutQuoteRequest(
		@NotNull UUID addressId
) {
}
