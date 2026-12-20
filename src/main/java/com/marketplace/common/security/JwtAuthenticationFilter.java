package com.marketplace.common.security;

import com.marketplace.user.entity.UserStatus;
import com.marketplace.user.repository.UserRepository;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

	private static final String BEARER_PREFIX = "Bearer ";
	private static final AntPathMatcher PATH_MATCHER = new AntPathMatcher();
	private static final List<String> PUBLIC_PATHS = List.of(
			"/actuator/health",
			"/actuator/health/**",
			"/api/v1/ping",
			"/api/v1/auth/register",
			"/api/v1/auth/login",
			"/api/v1/auth/refresh",
			"/api/v1/payments/webhooks/razorpay",
			"/swagger-ui/**",
			"/swagger-ui.html",
			"/v3/api-docs/**"
	);

	private final JwtService jwtService;
	private final UserRepository userRepository;
	private final RestAuthenticationEntryPoint authenticationEntryPoint;

	public JwtAuthenticationFilter(
			JwtService jwtService,
			UserRepository userRepository,
			RestAuthenticationEntryPoint authenticationEntryPoint
	) {
		this.jwtService = jwtService;
		this.userRepository = userRepository;
		this.authenticationEntryPoint = authenticationEntryPoint;
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		String path = request.getServletPath();
		for (String pattern : PUBLIC_PATHS) {
			if (PATH_MATCHER.match(pattern, path)) {
				return true;
			}
		}
		if ("GET".equalsIgnoreCase(request.getMethod())) {
			return PATH_MATCHER.match("/api/v1/categories/**", path)
					|| PATH_MATCHER.match("/api/v1/brands/**", path)
					|| PATH_MATCHER.match("/api/v1/products/**", path);
		}
		return false;
	}

	@Override
	protected void doFilterInternal(
			HttpServletRequest request,
			HttpServletResponse response,
			FilterChain filterChain
	) throws ServletException, IOException {
		String header = request.getHeader(HttpHeaders.AUTHORIZATION);
		if (header == null || !header.startsWith(BEARER_PREFIX)) {
			filterChain.doFilter(request, response);
			return;
		}

		String token = header.substring(BEARER_PREFIX.length()).trim();
		if (token.isEmpty()) {
			authenticationEntryPoint.writeError(response, HttpStatus.UNAUTHORIZED, "INVALID_TOKEN", "Invalid access token", request.getRequestURI());
			return;
		}

		AuthUser authUser;
		try {
			authUser = jwtService.parseAccessToken(token);
		} catch (ExpiredJwtException ex) {
			authenticationEntryPoint.writeError(response, HttpStatus.UNAUTHORIZED, "TOKEN_EXPIRED", "Access token has expired", request.getRequestURI());
			return;
		} catch (JwtException | IllegalArgumentException ex) {
			authenticationEntryPoint.writeError(response, HttpStatus.UNAUTHORIZED, "INVALID_TOKEN", "Invalid access token", request.getRequestURI());
			return;
		}

		// Re-check user status and tokenVersion on each request so BLOCKED/suspended/role-changed users lose old tokens immediately.
		Optional<UserRepository.UserAuthState> stateOpt = userRepository.findAuthStateById(authUser.id());
		if (stateOpt.isEmpty()) {
			authenticationEntryPoint.writeError(response, HttpStatus.UNAUTHORIZED, "INVALID_TOKEN", "Invalid access token", request.getRequestURI());
			return;
		}
		UserRepository.UserAuthState state = stateOpt.get();
		if (state.getStatus() == UserStatus.BLOCKED) {
			authenticationEntryPoint.writeError(response, HttpStatus.FORBIDDEN, "ACCOUNT_BLOCKED", "Account is blocked", request.getRequestURI());
			return;
		}
		if (state.getTokenVersion() != authUser.tokenVersion()) {
			authenticationEntryPoint.writeError(response, HttpStatus.UNAUTHORIZED, "TOKEN_REVOKED", "Access token is no longer valid", request.getRequestURI());
			return;
		}

		List<SimpleGrantedAuthority> authorities = authUser.roles().stream()
				.map(role -> role.startsWith("ROLE_") ? role : "ROLE_" + role)
				.map(SimpleGrantedAuthority::new)
				.toList();

		UsernamePasswordAuthenticationToken authentication =
				new UsernamePasswordAuthenticationToken(authUser, null, authorities);
		authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
		SecurityContextHolder.getContext().setAuthentication(authentication);

		filterChain.doFilter(request, response);
	}
}
