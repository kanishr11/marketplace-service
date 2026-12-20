package com.marketplace.common.security;

import com.marketplace.common.exception.ApiError;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

/**
 * Per-IP rate limiting for sensitive authentication endpoints.
 * Note: buckets are stored in-memory via ConcurrentHashMap for single-instance dev/MVP.
 * Move bucket storage to Redis (e.g. bucket4j-redis) before running multiple instances.
 */
@Component
public class AuthRateLimitFilter extends OncePerRequestFilter {

	private static final Map<String, Integer> ROUTE_LIMITS_PER_MINUTE = Map.of(
			"/api/v1/auth/login", 5,
			"/api/v1/auth/register", 3,
			"/api/v1/auth/refresh", 10
	);

	private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();
	private final ObjectMapper objectMapper;

	public AuthRateLimitFilter(ObjectMapper objectMapper) {
		this.objectMapper = objectMapper;
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		return !HttpMethod.POST.matches(request.getMethod())
				|| !ROUTE_LIMITS_PER_MINUTE.containsKey(request.getRequestURI());
	}

	@Override
	protected void doFilterInternal(
			HttpServletRequest request,
			HttpServletResponse response,
			FilterChain filterChain
	) throws ServletException, IOException {
		String path = request.getRequestURI();
		int limit = ROUTE_LIMITS_PER_MINUTE.get(path);
		String clientIp = request.getRemoteAddr();
		String key = path + ":" + clientIp;

		Bucket bucket = buckets.computeIfAbsent(key, k -> createBucket(limit));
		ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);
		if (probe.isConsumed()) {
			filterChain.doFilter(request, response);
			return;
		}

		long retryAfterSeconds = Math.max(1L, TimeUnit.NANOSECONDS.toSeconds(probe.getNanosToWaitForRefill()));
		response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
		response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		ApiError error = ApiError.of(
				HttpStatus.TOO_MANY_REQUESTS.value(),
				"RATE_LIMIT_EXCEEDED",
				"Too many requests. Please retry after " + retryAfterSeconds + " seconds.",
				path
		);
		objectMapper.writeValue(response.getOutputStream(), error);
	}

	private static Bucket createBucket(int capacityPerMinute) {
		Bandwidth limit = Bandwidth.builder()
				.capacity(capacityPerMinute)
				.refillGreedy(capacityPerMinute, Duration.ofMinutes(1))
				.build();
		return Bucket.builder().addLimit(limit).build();
	}
}
