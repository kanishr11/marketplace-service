package com.marketplace.cart.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record CheckoutQuoteResponse(
		UUID addressId,
		List<SellerQuoteGroupResponse> sellerGroups,
		BigDecimal subtotal,
		BigDecimal deliveryCharge,
		BigDecimal finalPayable,
		String currency
) {
}
