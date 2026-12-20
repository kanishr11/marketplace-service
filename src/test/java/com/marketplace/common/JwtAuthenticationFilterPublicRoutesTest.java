package com.marketplace.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.marketplace.common.security.JwtAuthenticationFilter;
import com.marketplace.common.security.JwtService;
import com.marketplace.common.security.RestAuthenticationEntryPoint;
import com.marketplace.user.repository.UserRepository;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class JwtAuthenticationFilterPublicRoutesTest {

	@ParameterizedTest
	@ValueSource(strings = {
			"/actuator/health",
			"/api/v1/ping",
			"/api/v1/auth/register",
			"/api/v1/auth/login",
			"/api/v1/auth/refresh"
	})
	void publicRoutesSkipJwtValidationEvenWithGarbageBearerToken(String path) throws Exception {
		JwtService jwtService = mock(JwtService.class);
		UserRepository userRepository = mock(UserRepository.class);
		RestAuthenticationEntryPoint entryPoint = mock(RestAuthenticationEntryPoint.class);

		JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtService, userRepository, entryPoint);

		MockHttpServletRequest request = new MockHttpServletRequest("POST", path);
		request.setServletPath(path);
		request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer expired.or.garbage.token");
		MockHttpServletResponse response = new MockHttpServletResponse();
		MockFilterChain chain = new MockFilterChain();

		filter.doFilter(request, response, chain);

		assertThat(chain.getRequest()).isNotNull();
		assertThat(response.getStatus()).isEqualTo(200);
		verifyNoInteractions(jwtService, userRepository, entryPoint);
	}
}
