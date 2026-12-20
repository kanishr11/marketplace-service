package com.marketplace.common.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Collection;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

	private static final String CLAIM_TOKEN_VERSION = "tokenVersion";

	private final JwtProperties properties;
	private final SecretKey signingKey;

	public JwtService(JwtProperties properties) {
		this.properties = properties;
		byte[] keyBytes = properties.getSecret().getBytes(StandardCharsets.UTF_8);
		if (keyBytes.length < 32) {
			throw new IllegalStateException("JWT secret must be at least 32 bytes long");
		}
		this.signingKey = Keys.hmacShaKeyFor(keyBytes);
	}

	public String createAccessToken(UUID userId, String email, Collection<String> roles, int tokenVersion) {
		return createAccessToken(userId, email, roles, tokenVersion, Instant.now());
	}

	public String createAccessToken(
			UUID userId,
			String email,
			Collection<String> roles,
			int tokenVersion,
			Instant issuedAt
	) {
		Instant expiresAt = issuedAt.plus(properties.getAccessTokenTtl());
		return Jwts.builder()
				.id(UUID.randomUUID().toString())
				.issuer(properties.getIssuer())
				.subject(userId.toString())
				.issuedAt(Date.from(issuedAt))
				.expiration(Date.from(expiresAt))
				.claim("email", email)
				.claim("roles", roles)
				.claim(CLAIM_TOKEN_VERSION, tokenVersion)
				.signWith(signingKey, Jwts.SIG.HS256)
				.compact();
	}

	public AuthUser parseAccessToken(String token) {
		Claims claims = Jwts.parser()
				.verifyWith(signingKey)
				.requireIssuer(properties.getIssuer())
				.build()
				.parseSignedClaims(token)
				.getPayload();

		UUID userId = UUID.fromString(claims.getSubject());
		String email = claims.get("email", String.class);
		Integer tokenVersion = claims.get(CLAIM_TOKEN_VERSION, Integer.class);
		if (tokenVersion == null) {
			throw new IllegalArgumentException("Missing tokenVersion claim");
		}
		Set<String> roles = new LinkedHashSet<>();
		Object rawRoles = claims.get("roles");
		if (rawRoles instanceof Collection<?> list) {
			for (Object item : list) {
				if (item != null) {
					roles.add(item.toString());
				}
			}
		}
		return new AuthUser(userId, email, Set.copyOf(roles), tokenVersion);
	}

	public long getAccessTokenTtlSeconds() {
		return properties.getAccessTokenTtl().toSeconds();
	}
}
