package com.marketplace.common;

import static org.assertj.core.api.Assertions.assertThat;

import com.marketplace.common.validation.AllowedStorageUrlValidator;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AllowedStorageUrlValidatorTest {

	private final AllowedStorageUrlValidator validator =
			new AllowedStorageUrlValidator(List.of("s3.amazonaws.com", "res.cloudinary.com"));

	@ParameterizedTest
	@ValueSource(strings = {
			"https://my-bucket.s3.amazonaws.com/kyc/doc1.pdf",
			"https://s3.amazonaws.com/my-bucket/doc.pdf",
			"https://res.cloudinary.com/demo/image/upload/v1/id.png"
	})
	void acceptsApprovedHttpsStorageUrls(String url) {
		assertThat(validator.isValid(url, null)).isTrue();
	}

	@ParameterizedTest
	@ValueSource(strings = {
			"http://my-bucket.s3.amazonaws.com/doc.pdf",
			"javascript:alert(1)",
			"data:text/html,<script>alert(1)</script>",
			"file:///etc/passwd",
			"https://evil.example.com/doc.pdf",
			"https://s3.amazonaws.com.evil.com/doc.pdf",
			"https://user:pass@s3.amazonaws.com/doc.pdf",
			"https://s3.amazonaws.com/"
	})
	void rejectsUnsafeOrUnapprovedUrls(String url) {
		assertThat(validator.isValid(url, null)).isFalse();
	}
}
