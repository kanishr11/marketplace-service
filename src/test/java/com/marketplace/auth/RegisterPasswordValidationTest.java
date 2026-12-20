package com.marketplace.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.marketplace.auth.dto.RegisterRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RegisterPasswordValidationTest {

	private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

	@ParameterizedTest
	@ValueSource(strings = { "short1", "onlyletters", "12345678", "abcdefg", "" })
	void weakPasswordsFailValidation(String password) {
		RegisterRequest request = new RegisterRequest("user@example.com", password, "Test User", null);
		Set<ConstraintViolation<RegisterRequest>> violations = validator.validateProperty(request, "password");
		assertThat(violations).isNotEmpty();
	}

	@Test
	void validPasswordPassesValidation() {
		RegisterRequest request = new RegisterRequest("user@example.com", "StrongPass1", "Test User", null);
		Set<ConstraintViolation<RegisterRequest>> violations = validator.validateProperty(request, "password");
		assertThat(violations).isEmpty();
	}
}
