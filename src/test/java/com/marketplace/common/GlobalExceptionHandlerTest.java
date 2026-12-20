package com.marketplace.common;

import static org.assertj.core.api.Assertions.assertThat;

import com.marketplace.common.exception.ApiError;
import com.marketplace.common.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

class GlobalExceptionHandlerTest {

	private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

	@Test
	void duplicateEmailDataIntegrityViolationMapsTo409() {
		DataIntegrityViolationException ex = new DataIntegrityViolationException(
				"could not execute statement",
				new RuntimeException("ERROR: duplicate key value violates unique constraint \"ux_users_email_lower\"")
		);
		MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/v1/auth/register");

		ResponseEntity<ApiError> response = handler.handleDataIntegrityViolation(ex, req);

		assertThat(response.getStatusCode().value()).isEqualTo(409);
		assertThat(response.getBody()).isNotNull();
		assertThat(response.getBody().code()).isEqualTo("EMAIL_ALREADY_EXISTS");
	}
}
