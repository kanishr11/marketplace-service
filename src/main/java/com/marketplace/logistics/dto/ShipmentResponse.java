package com.marketplace.logistics.dto;

import com.marketplace.logistics.entity.ShipmentStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ShipmentResponse(
		UUID shipmentId,
		UUID sellerOrderId,
		String sellerStoreName,
		String carrier,
		String trackingNumber,
		ShipmentStatus status,
		Instant shippedAt,
		Instant deliveredAt,
		List<TrackingEventResponse> events
) {
}
