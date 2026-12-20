package com.marketplace.auth.dto;

import java.util.Set;
import java.util.UUID;

public record UserSummaryResponse(
		UUID id,
		String email,
		String fullName,
		Set<String> roles
) {
}
