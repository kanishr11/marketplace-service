package com.marketplace.auth.service;

import com.marketplace.auth.entity.RefreshToken;
import com.marketplace.auth.repository.RefreshTokenRepository;
import com.marketplace.common.exception.ForbiddenException;
import com.marketplace.common.exception.UnauthorizedException;
import com.marketplace.common.security.JwtProperties;
import com.marketplace.user.entity.User;
import com.marketplace.user.entity.UserStatus;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RefreshTokenService {

	private static final int TOKEN_BYTES = 32;
	private static final SecureRandom SECURE_RANDOM = new SecureRandom();

	private final RefreshTokenRepository refreshTokenRepository;
	private final JwtProperties jwtProperties;

	public RefreshTokenService(RefreshTokenRepository refreshTokenRepository, JwtProperties jwtProperties) {
		this.refreshTokenRepository = refreshTokenRepository;
		this.jwtProperties = jwtProperties;
	}

	@Transactional
	public IssuedToken issueNewFamily(User user, String userAgent, String ipAddress) {
		return issue(user, UUID.randomUUID(), userAgent, ipAddress, Instant.now());
	}

	@Transactional(noRollbackFor = { UnauthorizedException.class, ForbiddenException.class })
	public RotatedToken rotate(String rawToken, String userAgent, String ipAddress) {
		Instant now = Instant.now();
		String tokenHash = hashToken(rawToken);
		RefreshToken existing = refreshTokenRepository.findByTokenHashForUpdate(tokenHash)
				.orElseThrow(() -> new UnauthorizedException("INVALID_REFRESH_TOKEN", "Invalid refresh token"));

		if (existing.isRevoked()) {
			// Reuse detected under row lock: revoke every active token in this family.
			refreshTokenRepository.revokeFamily(existing.getFamilyId(), now);
			throw new UnauthorizedException("REFRESH_TOKEN_REUSED", "Refresh token has already been used; session revoked");
		}

		if (existing.isExpired(now)) {
			existing.setRevokedAt(now);
			refreshTokenRepository.save(existing);
			throw new UnauthorizedException("REFRESH_TOKEN_EXPIRED", "Refresh token has expired");
		}

		User user = existing.getUser();
		if (user.getStatus() == UserStatus.BLOCKED) {
			refreshTokenRepository.revokeFamily(existing.getFamilyId(), now);
			throw new ForbiddenException("ACCOUNT_BLOCKED", "Account is blocked");
		}

		IssuedToken replacement = issue(user, existing.getFamilyId(), userAgent, ipAddress, now);
		existing.setRevokedAt(now);
		existing.setReplacedBy(replacement.entity().getId());
		refreshTokenRepository.save(existing);

		return new RotatedToken(user, replacement.rawToken());
	}

	@Transactional
	public boolean revokeOwnedToken(String rawToken, UUID authenticatedUserId) {
		if (rawToken == null || rawToken.isBlank()) {
			return false;
		}
		String tokenHash = hashToken(rawToken);
		Optional<RefreshToken> found = refreshTokenRepository.findByTokenHashForUpdate(tokenHash);
		if (found.isEmpty()) {
			return false;
		}
		RefreshToken token = found.get();
		if (!token.getUser().getId().equals(authenticatedUserId)) {
			throw new AccessDeniedException("Refresh token does not belong to the authenticated user");
		}
		if (token.isRevoked()) {
			return false;
		}
		token.setRevokedAt(Instant.now());
		refreshTokenRepository.save(token);
		return true;
	}

	@Transactional
	public int revokeAllForUser(UUID userId) {
		return refreshTokenRepository.revokeAllByUserId(userId, Instant.now());
	}

	private IssuedToken issue(User user, UUID familyId, String userAgent, String ipAddress, Instant now) {
		String rawToken = generateRawToken();
		RefreshToken entity = new RefreshToken();
		entity.setUser(user);
		entity.setTokenHash(hashToken(rawToken));
		entity.setFamilyId(familyId);
		entity.setExpiresAt(now.plus(jwtProperties.getRefreshTokenTtl()));
		entity.setUserAgent(truncate(userAgent, 255));
		entity.setIpAddress(truncate(ipAddress, 45));
		RefreshToken saved = refreshTokenRepository.save(entity);
		return new IssuedToken(saved, rawToken);
	}

	public static String generateRawToken() {
		byte[] bytes = new byte[TOKEN_BYTES];
		SECURE_RANDOM.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	public static String hashToken(String rawToken) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			byte[] hash = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(hash);
		} catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException("SHA-256 algorithm not available", ex);
		}
	}

	private static String truncate(String value, int maxLen) {
		if (value == null) {
			return null;
		}
		return value.length() <= maxLen ? value : value.substring(0, maxLen);
	}

	public record IssuedToken(RefreshToken entity, String rawToken) {
	}

	public record RotatedToken(User user, String rawToken) {
	}
}
