package com.marketplace.logistics.dto;

import java.time.Instant;
import java.util.UUID;

public record TrackingEventResponse(
		UUID id,
		String status,
		String note,
		Instant createdAt
) {
}
