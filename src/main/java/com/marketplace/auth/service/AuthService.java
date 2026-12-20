package com.marketplace.auth.service;

import com.marketplace.auth.dto.AuthResponse;
import com.marketplace.auth.dto.LoginRequest;
import com.marketplace.auth.dto.LogoutRequest;
import com.marketplace.auth.dto.LogoutResponse;
import com.marketplace.auth.dto.MeResponse;
import com.marketplace.auth.dto.RefreshRequest;
import com.marketplace.auth.dto.RegisterRequest;
import com.marketplace.auth.mapper.AuthMapper;
import com.marketplace.common.exception.ConflictException;
import com.marketplace.common.exception.ForbiddenException;
import com.marketplace.common.exception.ResourceNotFoundException;
import com.marketplace.common.exception.UnauthorizedException;
import com.marketplace.common.security.CurrentUser;
import com.marketplace.common.security.JwtService;
import com.marketplace.user.entity.Role;
import com.marketplace.user.entity.RoleName;
import com.marketplace.user.entity.User;
import com.marketplace.user.entity.UserStatus;
import com.marketplace.user.repository.RoleRepository;
import com.marketplace.user.repository.UserRepository;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

	private static final String INVALID_CREDENTIALS_MESSAGE = "Invalid email or password";

	private final UserRepository userRepository;
	private final RoleRepository roleRepository;
	private final PasswordEncoder passwordEncoder;
	private final JwtService jwtService;
	private final RefreshTokenService refreshTokenService;
	private final AuthMapper authMapper;
	private final CurrentUser currentUser;

	public AuthService(
			UserRepository userRepository,
			RoleRepository roleRepository,
			PasswordEncoder passwordEncoder,
			JwtService jwtService,
			RefreshTokenService refreshTokenService,
			AuthMapper authMapper,
			CurrentUser currentUser
	) {
		this.userRepository = userRepository;
		this.roleRepository = roleRepository;
		this.passwordEncoder = passwordEncoder;
		this.jwtService = jwtService;
		this.refreshTokenService = refreshTokenService;
		this.authMapper = authMapper;
		this.currentUser = currentUser;
	}

	@Transactional
	public AuthResponse register(RegisterRequest request, String userAgent, String ipAddress) {
		String email = normalizeEmail(request.email());
		String phone = normalizePhone(request.phone());

		if (userRepository.existsByEmailIgnoreCase(email)) {
			throw new ConflictException("EMAIL_ALREADY_EXISTS", "An account with this email already exists");
		}
		if (phone != null && userRepository.existsByPhone(phone)) {
			throw new ConflictException("PHONE_ALREADY_EXISTS", "An account with this phone number already exists");
		}

		Role customerRole = roleRepository.findByName(RoleName.CUSTOMER)
				.orElseThrow(() -> new IllegalStateException("CUSTOMER role is not seeded"));

		User user = new User();
		user.setEmail(email);
		user.setPhone(phone);
		user.setFullName(request.fullName().trim());
		user.setPasswordHash(passwordEncoder.encode(request.password()));
		user.setStatus(UserStatus.ACTIVE);
		user.setEmailVerified(false);
		user.getRoles().add(customerRole);

		User saved = userRepository.save(user);
		String refreshToken = refreshTokenService.issueNewFamily(saved, userAgent, ipAddress).rawToken();
		return buildAuthResponse(saved, refreshToken);
	}

	@Transactional
	public AuthResponse login(LoginRequest request, String userAgent, String ipAddress) {
		String email = normalizeEmail(request.email());
		User user = userRepository.findByEmailIgnoreCase(email)
				.orElseThrow(() -> new UnauthorizedException("INVALID_CREDENTIALS", INVALID_CREDENTIALS_MESSAGE));

		if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
			throw new UnauthorizedException("INVALID_CREDENTIALS", INVALID_CREDENTIALS_MESSAGE);
		}
		if (user.getStatus() == UserStatus.BLOCKED) {
			throw new ForbiddenException("ACCOUNT_BLOCKED", "Account is blocked");
		}

		String refreshToken = refreshTokenService.issueNewFamily(user, userAgent, ipAddress).rawToken();
		return buildAuthResponse(user, refreshToken);
	}

	@Transactional(noRollbackFor = { UnauthorizedException.class, ForbiddenException.class })
	public AuthResponse refresh(RefreshRequest request, String userAgent, String ipAddress) {
		RefreshTokenService.RotatedToken rotated = refreshTokenService.rotate(
				request.refreshToken(), userAgent, ipAddress
		);
		User user = userRepository.findWithRolesById(rotated.user().getId())
				.orElseThrow(() -> new UnauthorizedException("INVALID_REFRESH_TOKEN", "Invalid refresh token"));
		return buildAuthResponse(user, rotated.rawToken());
	}

	@Transactional
	public LogoutResponse logout(LogoutRequest request) {
		boolean revokedNow = refreshTokenService.revokeOwnedToken(request.refreshToken(), currentUser.id());
		if (revokedNow) {
			return new LogoutResponse("Logged out successfully", false);
		}
		return new LogoutResponse("User is already logged out", true);
	}

	@Transactional
	public LogoutResponse logoutAll() {
		UUID userId = currentUser.id();
		User user = userRepository.findById(userId)
				.orElseThrow(() -> new ResourceNotFoundException("User not found"));
		user.incrementTokenVersion();
		userRepository.save(user);
		int revokedCount = refreshTokenService.revokeAllForUser(userId);
		return new LogoutResponse("Logged out from all devices (" + revokedCount + " sessions revoked)", revokedCount == 0);
	}

	@Transactional(readOnly = true)
	public MeResponse me() {
		User user = userRepository.findWithRolesById(currentUser.id())
				.orElseThrow(() -> new ResourceNotFoundException("User not found"));
		return authMapper.toMeResponse(user);
	}

	private AuthResponse buildAuthResponse(User user, String refreshToken) {
		Set<String> roleNames = authMapper.mapRoleNames(user.getRoles());
		String accessToken = jwtService.createAccessToken(
				user.getId(),
				user.getEmail(),
				roleNames,
				user.getTokenVersion()
		);
		return AuthResponse.bearer(
				accessToken,
				refreshToken,
				jwtService.getAccessTokenTtlSeconds(),
				authMapper.toUserSummary(user)
		);
	}

	private static String normalizeEmail(String email) {
		return email.trim().toLowerCase(Locale.ROOT);
	}

	private static String normalizePhone(String phone) {
		if (phone == null) {
			return null;
		}
		String trimmed = phone.trim();
		return trimmed.isEmpty() ? null : trimmed;
	}
}
