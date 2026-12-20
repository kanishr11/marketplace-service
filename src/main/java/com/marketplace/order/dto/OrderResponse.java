package com.marketplace.order.dto;

import com.marketplace.order.entity.OrderStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OrderResponse(
		UUID id,
		String orderNumber,
		OrderStatus status,
		AddressSnapshotResponse shippingAddress,
		BigDecimal subtotal,
		BigDecimal deliveryCharge,
		BigDecimal total,
		Instant createdAt,
		Instant updatedAt,
		List<SellerOrderGroupResponse> sellerOrders
) {
}
