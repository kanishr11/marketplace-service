package com.marketplace.order.dto;

import com.marketplace.order.entity.SellerOrderStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record SellerSubOrderResponse(
		UUID sellerOrderId,
		UUID orderId,
		String orderNumber,
		SellerOrderStatus status,
		BigDecimal subtotal,
		AddressSnapshotResponse shippingAddress,
		Instant createdAt,
		List<OrderItemResponse> items
) {
}
