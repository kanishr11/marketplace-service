package com.marketplace.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.marketplace.common.security.AuthUser;
import com.marketplace.common.security.JwtProperties;
import com.marketplace.common.security.JwtService;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.security.SignatureException;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

	private static final String SECRET = "test-jwt-secret-key-that-is-at-least-32-bytes-long";
	private JwtService jwtService;

	@BeforeEach
	void setUp() {
		JwtProperties props = new JwtProperties();
		props.setSecret(SECRET);
		props.setIssuer("marketplace-backend");
		props.setAccessTokenTtl(Duration.ofMinutes(15));
		props.setRefreshTokenTtl(Duration.ofDays(7));
		props.validate();
		jwtService = new JwtService(props);
	}

	@Test
	void createAndParseAccessToken() {
		UUID userId = UUID.randomUUID();
		String token = jwtService.createAccessToken(userId, "alice@example.com", Set.of("CUSTOMER", "SELLER"), 3);

		AuthUser parsed = jwtService.parseAccessToken(token);
		assertThat(parsed.id()).isEqualTo(userId);
		assertThat(parsed.email()).isEqualTo("alice@example.com");
		assertThat(parsed.roles()).containsExactlyInAnyOrder("CUSTOMER", "SELLER");
		assertThat(parsed.tokenVersion()).isEqualTo(3);
	}

	@Test
	void expiredTokenThrowsExpiredJwtException() {
		UUID userId = UUID.randomUUID();
		Instant past = Instant.now().minus(Duration.ofMinutes(30));
		String expiredToken = jwtService.createAccessToken(userId, "alice@example.com", Set.of("CUSTOMER"), 0, past);

		assertThatThrownBy(() -> jwtService.parseAccessToken(expiredToken))
				.isInstanceOf(ExpiredJwtException.class);
	}

	@Test
	void tamperedSignatureThrowsSignatureException() {
		UUID userId = UUID.randomUUID();
		String token = jwtService.createAccessToken(userId, "alice@example.com", Set.of("CUSTOMER"), 0);
		String tampered = token.substring(0, token.length() - 2) + (token.endsWith("aa") ? "bb" : "aa");

		assertThatThrownBy(() -> jwtService.parseAccessToken(tampered))
				.isInstanceOf(SignatureException.class);
	}

	@Test
	void shortSecretFailsValidation() {
		JwtProperties props = new JwtProperties();
		props.setSecret("too-short");
		assertThatThrownBy(props::validate)
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("32 bytes");
	}
}
