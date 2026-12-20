package com.marketplace.order.dto;

public record AddressSnapshotResponse(
		String fullName,
		String phone,
		String line1,
		String line2,
		String city,
		String state,
		String postalCode,
		String country
) {
}
