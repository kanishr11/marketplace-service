package com.marketplace.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.marketplace.auth.entity.RefreshToken;
import com.marketplace.auth.repository.RefreshTokenRepository;
import com.marketplace.auth.service.RefreshTokenService;
import com.marketplace.common.exception.ForbiddenException;
import com.marketplace.common.exception.UnauthorizedException;
import com.marketplace.common.security.JwtProperties;
import com.marketplace.user.entity.User;
import com.marketplace.user.entity.UserStatus;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

class RefreshTokenServiceTest {

	private RefreshTokenRepository repository;
	private RefreshTokenService service;

	@BeforeEach
	void setUp() {
		repository = mock(RefreshTokenRepository.class);
		JwtProperties props = new JwtProperties();
		props.setSecret("test-jwt-secret-key-that-is-at-least-32-bytes-long");
		props.setRefreshTokenTtl(Duration.ofDays(7));
		service = new RefreshTokenService(repository, props);
	}

	@Test
	void rotateRevokesOldAndIssuesNewInSameFamily() {
		User user = activeUser();
		UUID familyId = UUID.randomUUID();
		String rawOld = RefreshTokenService.generateRawToken();
		RefreshToken oldToken = token(user, familyId, rawOld, Instant.now().plusSeconds(3600), null);

		when(repository.findByTokenHashForUpdate(RefreshTokenService.hashToken(rawOld))).thenReturn(Optional.of(oldToken));
		when(repository.save(any(RefreshToken.class))).thenAnswer(inv -> {
			RefreshToken rt = inv.getArgument(0);
			if (rt.getId() == null) {
				rt.setId(UUID.randomUUID());
			}
			return rt;
		});

		RefreshTokenService.RotatedToken rotated = service.rotate(rawOld, "JUnit", "127.0.0.1");

		assertThat(rotated.rawToken()).isNotBlank().isNotEqualTo(rawOld);
		assertThat(oldToken.isRevoked()).isTrue();
		assertThat(oldToken.getReplacedBy()).isNotNull();
	}

	@Test
	void reusingRevokedTokenRevokesEntireFamily() {
		User user = activeUser();
		UUID familyId = UUID.randomUUID();
		String rawRevoked = RefreshTokenService.generateRawToken();
		RefreshToken revoked = token(user, familyId, rawRevoked, Instant.now().plusSeconds(3600), Instant.now().minusSeconds(10));

		when(repository.findByTokenHashForUpdate(RefreshTokenService.hashToken(rawRevoked))).thenReturn(Optional.of(revoked));

		assertThatThrownBy(() -> service.rotate(rawRevoked, "JUnit", "127.0.0.1"))
				.isInstanceOf(UnauthorizedException.class)
				.extracting("code")
				.isEqualTo("REFRESH_TOKEN_REUSED");

		verify(repository).revokeFamily(eq(familyId), any(Instant.class));
	}

	@Test
	void blockedUserRefreshRevokesFamilyAndThrowsForbidden() {
		User user = activeUser();
		user.setStatus(UserStatus.BLOCKED);
		UUID familyId = UUID.randomUUID();
		String raw = RefreshTokenService.generateRawToken();
		RefreshToken active = token(user, familyId, raw, Instant.now().plusSeconds(3600), null);

		when(repository.findByTokenHashForUpdate(RefreshTokenService.hashToken(raw))).thenReturn(Optional.of(active));

		assertThatThrownBy(() -> service.rotate(raw, "JUnit", "127.0.0.1"))
				.isInstanceOf(ForbiddenException.class)
				.extracting("code")
				.isEqualTo("ACCOUNT_BLOCKED");

		verify(repository).revokeFamily(eq(familyId), any(Instant.class));
	}

	@Test
	void revokeOwnedTokenRejectsDifferentUserWithAccessDenied() {
		User owner = activeUser();
		UUID otherUserId = UUID.randomUUID();
		String raw = RefreshTokenService.generateRawToken();
		RefreshToken active = token(owner, UUID.randomUUID(), raw, Instant.now().plusSeconds(3600), null);

		when(repository.findByTokenHashForUpdate(RefreshTokenService.hashToken(raw))).thenReturn(Optional.of(active));

		assertThatThrownBy(() -> service.revokeOwnedToken(raw, otherUserId))
				.isInstanceOf(AccessDeniedException.class);
		assertThat(active.isRevoked()).isFalse();
	}

	private static User activeUser() {
		User user = new User();
		user.setId(UUID.randomUUID());
		user.setEmail("user@example.com");
		user.setStatus(UserStatus.ACTIVE);
		return user;
	}

	private static RefreshToken token(User user, UUID familyId, String raw, Instant expiresAt, Instant revokedAt) {
		RefreshToken rt = new RefreshToken();
		rt.setId(UUID.randomUUID());
		rt.setUser(user);
		rt.setFamilyId(familyId);
		rt.setTokenHash(RefreshTokenService.hashToken(raw));
		rt.setExpiresAt(expiresAt);
		rt.setRevokedAt(revokedAt);
		return rt;
	}
}
