package com.marketplace.auth.dto;

public record AuthResponse(
		String accessToken,
		String refreshToken,
		String tokenType,
		long expiresIn,
		UserSummaryResponse user
) {
	public static AuthResponse bearer(String accessToken, String refreshToken, long expiresIn, UserSummaryResponse user) {
		return new AuthResponse(accessToken, refreshToken, "Bearer", expiresIn, user);
	}
}
