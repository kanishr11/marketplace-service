package com.marketplace.common;

import static org.assertj.core.api.Assertions.assertThat;

import com.marketplace.common.security.AuthRateLimitFilter;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

class AuthRateLimitFilterTest {

	private final AuthRateLimitFilter filter = new AuthRateLimitFilter(JsonMapper.builder().build());

	@Test
	void loginIsLimitedTo5PerMinutePerIp() throws Exception {
		assertLimit("/api/v1/auth/login", "192.0.2.1", 5);
	}

	@Test
	void registerIsLimitedTo3PerMinutePerIp() throws Exception {
		assertLimit("/api/v1/auth/register", "192.0.2.2", 3);
	}

	@Test
	void refreshIsLimitedTo10PerMinutePerIp() throws Exception {
		assertLimit("/api/v1/auth/refresh", "192.0.2.3", 10);
	}

	private void assertLimit(String path, String ip, int allowed) throws Exception {
		for (int i = 0; i < allowed; i++) {
			MockHttpServletRequest req = new MockHttpServletRequest("POST", path);
			req.setRemoteAddr(ip);
			MockHttpServletResponse res = new MockHttpServletResponse();
			MockFilterChain chain = new MockFilterChain();
			filter.doFilter(req, res, chain);
			assertThat(res.getStatus()).isEqualTo(200);
			assertThat(chain.getRequest()).isNotNull();
		}

		MockHttpServletRequest blockedReq = new MockHttpServletRequest("POST", path);
		blockedReq.setRemoteAddr(ip);
		MockHttpServletResponse blockedRes = new MockHttpServletResponse();
		MockFilterChain blockedChain = new MockFilterChain();
		filter.doFilter(blockedReq, blockedRes, blockedChain);

		assertThat(blockedRes.getStatus()).isEqualTo(429);
		assertThat(blockedRes.getHeader("Retry-After")).isNotBlank();
		assertThat(blockedChain.getRequest()).isNull();
	}
}
