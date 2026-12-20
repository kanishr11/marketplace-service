package com.marketplace.common.security;

import java.util.Set;
import java.util.UUID;

public record AuthUser(
		UUID id,
		String email,
		Set<String> roles,
		int tokenVersion
) {
}
