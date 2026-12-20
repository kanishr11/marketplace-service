package com.marketplace.cart.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record SellerQuoteGroupResponse(
		UUID sellerProfileId,
		String sellerStoreName,
		List<CartItemResponse> items,
		BigDecimal subtotal
) {
}
