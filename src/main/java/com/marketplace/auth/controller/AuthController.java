package com.marketplace.auth.controller;

import com.marketplace.auth.dto.AuthResponse;
import com.marketplace.auth.dto.LoginRequest;
import com.marketplace.auth.dto.LogoutRequest;
import com.marketplace.auth.dto.LogoutResponse;
import com.marketplace.auth.dto.MeResponse;
import com.marketplace.auth.dto.RefreshRequest;
import com.marketplace.auth.dto.RegisterRequest;
import com.marketplace.auth.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Auth", description = "Authentication, tokens, and current user")
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

	private final AuthService authService;

	public AuthController(AuthService authService) {
		this.authService = authService;
	}

	@Operation(summary = "Register a new customer account")
	@PostMapping("/register")
	public ResponseEntity<AuthResponse> register(
			@Valid @RequestBody RegisterRequest request,
			HttpServletRequest httpRequest
	) {
		AuthResponse response = authService.register(
				request,
				httpRequest.getHeader(HttpHeaders.USER_AGENT),
				httpRequest.getRemoteAddr()
		);
		return ResponseEntity.status(HttpStatus.CREATED).body(response);
	}

	@Operation(summary = "Authenticate with email and password")
	@PostMapping("/login")
	public ResponseEntity<AuthResponse> login(
			@Valid @RequestBody LoginRequest request,
			HttpServletRequest httpRequest
	) {
		AuthResponse response = authService.login(
				request,
				httpRequest.getHeader(HttpHeaders.USER_AGENT),
				httpRequest.getRemoteAddr()
		);
		return ResponseEntity.ok(response);
	}

	@Operation(summary = "Rotate refresh token and issue a new access token")
	@PostMapping("/refresh")
	public ResponseEntity<AuthResponse> refresh(
			@Valid @RequestBody RefreshRequest request,
			HttpServletRequest httpRequest
	) {
		AuthResponse response = authService.refresh(
				request,
				httpRequest.getHeader(HttpHeaders.USER_AGENT),
				httpRequest.getRemoteAddr()
		);
		return ResponseEntity.ok(response);
	}

	@Operation(summary = "Revoke a refresh token owned by the current user (idempotent)", security = @SecurityRequirement(name = "bearerAuth"))
	@PostMapping("/logout")
	public ResponseEntity<LogoutResponse> logout(@Valid @RequestBody LogoutRequest request) {
		return ResponseEntity.ok(authService.logout(request));
	}

	@Operation(summary = "Revoke all refresh tokens and invalidate active access tokens for the current user", security = @SecurityRequirement(name = "bearerAuth"))
	@PostMapping("/logout-all")
	public ResponseEntity<LogoutResponse> logoutAll() {
		return ResponseEntity.ok(authService.logoutAll());
	}

	@Operation(summary = "Get the currently authenticated user", security = @SecurityRequirement(name = "bearerAuth"))
	@GetMapping("/me")
	public ResponseEntity<MeResponse> me() {
		return ResponseEntity.ok(authService.me());
	}
}
