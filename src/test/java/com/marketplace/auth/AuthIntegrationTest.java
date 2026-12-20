package com.marketplace.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.marketplace.TestcontainersConfiguration;
import com.marketplace.common.security.JwtService;
import com.marketplace.user.entity.Role;
import com.marketplace.user.entity.RoleName;
import com.marketplace.user.entity.User;
import com.marketplace.user.entity.UserStatus;
import com.marketplace.user.repository.RoleRepository;
import com.marketplace.user.repository.UserRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class AuthIntegrationTest {

	private static final AtomicInteger IP_SEQ = new AtomicInteger(10);

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private RoleRepository roleRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private JwtService jwtService;

	private static String nextIp() {
		return "10.10.0." + IP_SEQ.incrementAndGet();
	}

	@Test
	void registerValidatesDuplicatesWeakPasswordAndIgnoresClientSuppliedRoles() throws Exception {
		String email = "cust-" + UUID.randomUUID() + "@example.com";
		String body = """
				{
				  "email": "%s",
				  "password": "Password1",
				  "fullName": "Jane Customer",
				  "roles": ["ADMIN", "SELLER"],
				  "role": "ADMIN"
				}
				""".formatted(email.toUpperCase());

		mockMvc.perform(post("/api/v1/auth/register")
						.with(r -> { r.setRemoteAddr(nextIp()); return r; })
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.accessToken").isNotEmpty())
				.andExpect(jsonPath("$.refreshToken").isNotEmpty())
				.andExpect(jsonPath("$.tokenType").value("Bearer"))
				.andExpect(jsonPath("$.expiresIn").isNumber())
				.andExpect(jsonPath("$.user.email").value(email))
				.andExpect(jsonPath("$.user.roles.length()").value(1))
				.andExpect(jsonPath("$.user.roles[0]").value("CUSTOMER"));

		mockMvc.perform(post("/api/v1/auth/register")
						.with(r -> { r.setRemoteAddr(nextIp()); return r; })
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("EMAIL_ALREADY_EXISTS"));

		String weakBody = """
				{
				  "email": "weak-%s@example.com",
				  "password": "onlyletters",
				  "fullName": "Weak User"
				}
				""".formatted(UUID.randomUUID());
		mockMvc.perform(post("/api/v1/auth/register")
						.with(r -> { r.setRemoteAddr(nextIp()); return r; })
						.contentType(MediaType.APPLICATION_JSON)
						.content(weakBody))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.fieldErrors[0].field").value("password"));
	}

	@Test
	void loginHandlesSuccessBadCredentialsUnknownEmailWithSameMessageAndBlockedUser() throws Exception {
		String email = "login-" + UUID.randomUUID() + "@example.com";
		registerUser(email, "Password1");

		mockMvc.perform(post("/api/v1/auth/login")
						.with(r -> { r.setRemoteAddr(nextIp()); return r; })
						.contentType(MediaType.APPLICATION_JSON)
						.content(loginJson(email, "Password1")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.accessToken").isNotEmpty())
				.andExpect(jsonPath("$.user.email").value(email));

		MvcResult wrongPw = mockMvc.perform(post("/api/v1/auth/login")
						.with(r -> { r.setRemoteAddr(nextIp()); return r; })
						.contentType(MediaType.APPLICATION_JSON)
						.content(loginJson(email, "WrongPass1")))
				.andExpect(status().isUnauthorized())
				.andReturn();

		MvcResult unknownEmail = mockMvc.perform(post("/api/v1/auth/login")
						.with(r -> { r.setRemoteAddr(nextIp()); return r; })
						.contentType(MediaType.APPLICATION_JSON)
						.content(loginJson("missing-" + UUID.randomUUID() + "@example.com", "WrongPass1")))
				.andExpect(status().isUnauthorized())
				.andReturn();

		JsonNode wrongPwNode = objectMapper.readTree(wrongPw.getResponse().getContentAsString());
		JsonNode unknownNode = objectMapper.readTree(unknownEmail.getResponse().getContentAsString());
		assertThat(wrongPwNode.get("message").asString()).isEqualTo(unknownNode.get("message").asString());

		User user = userRepository.findByEmailIgnoreCase(email).orElseThrow();
		user.setStatus(UserStatus.BLOCKED);
		userRepository.save(user);

		mockMvc.perform(post("/api/v1/auth/login")
						.with(r -> { r.setRemoteAddr(nextIp()); return r; })
						.contentType(MediaType.APPLICATION_JSON)
						.content(loginJson(email, "Password1")))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("ACCOUNT_BLOCKED"));
	}

	@Test
	void roleBasedAccessAndLogoutOwnershipAndLogoutAllWork() throws Exception {
		mockMvc.perform(get("/api/v1/auth/me"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

		JsonNode customerA = registerUser("custa-" + UUID.randomUUID() + "@example.com", "Password1");
		String tokenA = customerA.get("accessToken").asString();
		String refreshA = customerA.get("refreshToken").asString();

		JsonNode customerB = registerUser("custb-" + UUID.randomUUID() + "@example.com", "Password1");
		String tokenB = customerB.get("accessToken").asString();

		mockMvc.perform(get("/api/v1/admin/sellers/applications")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

		mockMvc.perform(get("/api/v1/auth/me")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.canSwitchToSeller").value(false));

		// User B cannot revoke User A's refresh token -> 403
		mockMvc.perform(post("/api/v1/auth/logout")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"refreshToken": "%s"}
								""".formatted(refreshA)))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

		// Logout-all invalidates tokenVersion immediately -> old access token returns 401 TOKEN_REVOKED
		mockMvc.perform(post("/api/v1/auth/logout-all")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.alreadyLoggedOut").value(false));

		mockMvc.perform(get("/api/v1/auth/me")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("TOKEN_REVOKED"));

		// ADMIN can access real admin endpoint -> 200
		User admin = createUserWithRole("admin-" + UUID.randomUUID() + "@example.com", "AdminPass1", RoleName.ADMIN);
		String adminToken = loginUser(admin.getEmail(), "AdminPass1").get("accessToken").asString();

		mockMvc.perform(get("/api/v1/admin/sellers/applications")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isOk());
	}

	@Test
	void concurrentRefreshAllowsOnlyOneAndRevokesFamily() throws Exception {
		String email = "conc-refresh-" + UUID.randomUUID() + "@example.com";
		JsonNode initial = registerUser(email, "Password1");
		String sharedRefresh = initial.get("refreshToken").asString();

		ExecutorService executor = Executors.newFixedThreadPool(2);
		CountDownLatch ready = new CountDownLatch(2);
		CountDownLatch start = new CountDownLatch(1);
		Callable<MvcResult> call = () -> {
			ready.countDown();
			start.await();
			return mockMvc.perform(post("/api/v1/auth/refresh")
							.with(r -> { r.setRemoteAddr(nextIp()); return r; })
							.contentType(MediaType.APPLICATION_JSON)
							.content("""
									{"refreshToken": "%s"}
									""".formatted(sharedRefresh)))
					.andReturn();
		};
		try {
			Future<MvcResult> f1 = executor.submit(call);
			Future<MvcResult> f2 = executor.submit(call);
			ready.await();
			start.countDown();

			List<MvcResult> results = List.of(f1.get(), f2.get());
			long okCount = results.stream().filter(r -> r.getResponse().getStatus() == 200).count();
			long unauthCount = results.stream().filter(r -> r.getResponse().getStatus() == 401).count();
			assertThat(okCount).isEqualTo(1);
			assertThat(unauthCount).isEqualTo(1);

			// The newly issued token in the same family must also be revoked
			MvcResult okResult = results.stream()
					.filter(r -> r.getResponse().getStatus() == 200)
					.findFirst()
					.orElseThrow();
			String newRefresh = objectMapper.readTree(okResult.getResponse().getContentAsString())
					.get("refreshToken").asString();

			mockMvc.perform(post("/api/v1/auth/refresh")
							.with(r -> { r.setRemoteAddr(nextIp()); return r; })
							.contentType(MediaType.APPLICATION_JSON)
							.content("""
									{"refreshToken": "%s"}
									""".formatted(newRefresh)))
					.andExpect(status().isUnauthorized());
		} finally {
			executor.shutdownNow();
		}
	}

	@Test
	void expiredAccessTokenReturns401OnProtectedRoute() throws Exception {
		String email = "expired-" + UUID.randomUUID() + "@example.com";
		registerUser(email, "Password1");
		User user = userRepository.findByEmailIgnoreCase(email).orElseThrow();

		String expired = jwtService.createAccessToken(
				user.getId(),
				user.getEmail(),
				Set.of("CUSTOMER"),
				user.getTokenVersion(),
				Instant.now().minus(Duration.ofHours(1))
		);

		mockMvc.perform(get("/api/v1/auth/me")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("TOKEN_EXPIRED"));
	}

	private JsonNode registerUser(String email, String password) throws Exception {
		MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
						.with(r -> { r.setRemoteAddr(nextIp()); return r; })
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "email": "%s",
								  "password": "%s",
								  "fullName": "Test User"
								}
								""".formatted(email, password)))
				.andExpect(status().isCreated())
				.andReturn();
		return objectMapper.readTree(result.getResponse().getContentAsString());
	}

	private JsonNode loginUser(String email, String password) throws Exception {
		MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
						.with(r -> { r.setRemoteAddr(nextIp()); return r; })
						.contentType(MediaType.APPLICATION_JSON)
						.content(loginJson(email, password)))
				.andExpect(status().isOk())
				.andReturn();
		return objectMapper.readTree(result.getResponse().getContentAsString());
	}

	private User createUserWithRole(String email, String password, RoleName roleName) {
		Role role = roleRepository.findByName(roleName).orElseThrow();
		User user = new User();
		user.setEmail(email);
		user.setFullName(roleName.name() + " User");
		user.setPasswordHash(passwordEncoder.encode(password));
		user.setStatus(UserStatus.ACTIVE);
		user.setEmailVerified(true);
		user.getRoles().add(role);
		return userRepository.save(user);
	}

	private static String loginJson(String email, String password) {
		return """
				{"email": "%s", "password": "%s"}
				""".formatted(email, password);
	}
}
