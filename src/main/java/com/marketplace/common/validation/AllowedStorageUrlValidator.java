package com.marketplace.common.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class AllowedStorageUrlValidator implements ConstraintValidator<AllowedStorageUrl, String> {

	private final List<String> allowedHosts;

	public AllowedStorageUrlValidator(
			@Value("${app.storage.allowed-hosts:s3.amazonaws.com,res.cloudinary.com}") List<String> allowedHosts
	) {
		this.allowedHosts = allowedHosts.stream()
				.map(h -> h.trim().toLowerCase(Locale.ROOT))
				.filter(h -> !h.isEmpty())
				.toList();
	}

	@Override
	public boolean isValid(String value, ConstraintValidatorContext context) {
		if (value == null || value.isBlank()) {
			return true; // @NotBlank handles presence
		}
		URI uri;
		try {
			uri = URI.create(value.trim());
		} catch (IllegalArgumentException ex) {
			return false;
		}

		String scheme = uri.getScheme();
		if (scheme == null || !"https".equalsIgnoreCase(scheme)) {
			return false;
		}
		if (uri.getRawUserInfo() != null) {
			return false;
		}
		String host = uri.getHost();
		if (host == null || host.isBlank()) {
			return false;
		}
		String normalizedHost = host.toLowerCase(Locale.ROOT);
		boolean hostAllowed = allowedHosts.stream()
				.anyMatch(allowed -> normalizedHost.equals(allowed) || normalizedHost.endsWith("." + allowed));
		if (!hostAllowed) {
			return false;
		}
		String path = uri.getRawPath();
		return path != null && path.length() > 1 && path.startsWith("/");
	}
}
