package com.marketplace.user.dto;

import java.time.Instant;
import java.util.UUID;

public record AddressResponse(
		UUID id,
		String fullName,
		String phone,
		String line1,
		String line2,
		String city,
		String state,
		String postalCode,
		String country,
		boolean isDefault,
		Instant createdAt,
		Instant updatedAt
) {
}
