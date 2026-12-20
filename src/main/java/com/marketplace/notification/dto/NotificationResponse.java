package com.marketplace.notification.dto;

import java.time.Instant;
import java.util.UUID;

public record NotificationResponse(
		UUID id,
		String title,
		String body,
		String type,
		boolean read,
		Instant createdAt
) {
}
