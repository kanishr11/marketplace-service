package com.marketplace.logistics.dto;

import com.marketplace.order.entity.OrderStatus;
import java.util.List;
import java.util.UUID;

public record OrderTrackingResponse(
		UUID orderId,
		String orderNumber,
		OrderStatus orderStatus,
		List<ShipmentResponse> shipments
) {
}
