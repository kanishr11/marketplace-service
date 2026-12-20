package com.marketplace.order.dto;

import com.marketplace.order.entity.SellerOrderStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record SellerOrderGroupResponse(
		UUID sellerOrderId,
		UUID sellerProfileId,
		String sellerStoreName,
		BigDecimal subtotal,
		SellerOrderStatus status,
		Instant createdAt,
		List<OrderItemResponse> items
) {
}
