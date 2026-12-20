package com.marketplace.auth.dto;

public record LogoutResponse(
		String message,
		boolean alreadyLoggedOut
) {
}
