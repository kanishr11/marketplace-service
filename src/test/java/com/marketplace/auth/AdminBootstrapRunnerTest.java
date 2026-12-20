package com.marketplace.auth;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.marketplace.auth.service.AdminBootstrapRunner;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AdminBootstrapRunnerTest {

	@ParameterizedTest
	@ValueSource(strings = {
			"Short1!a",
			"alllowercase123!",
			"NoDigitsHere!!",
			"NoSpecialChar12"
	})
	void weakAdminPasswordsFailStartup(String password) {
		assertThatThrownBy(() -> AdminBootstrapRunner.validateAdminPassword(password))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("12 characters");
	}

	@Test
	void strongAdminPasswordPasses() {
		assertThatCode(() -> AdminBootstrapRunner.validateAdminPassword("StrongAdmin#2026"))
				.doesNotThrowAnyException();
	}
}
