package com.marketplace.common.config;

import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
public class CorsConfig {

	@Value("${app.cors.allowed-origins:}")
	private List<String> allowedOrigins;

	@Bean
	public CorsConfigurationSource corsConfigurationSource() {
		List<String> sanitized = allowedOrigins.stream()
				.map(String::trim)
				.filter(origin -> !origin.isEmpty())
				.toList();

		if (sanitized.contains("*")) {
			throw new IllegalStateException(
					"app.cors.allowed-origins must not contain wildcard '*' when allowCredentials=true; specify explicit frontend origins"
			);
		}

		CorsConfiguration configuration = new CorsConfiguration();
		configuration.setAllowedOrigins(sanitized);
		configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
		configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Requested-With"));
		configuration.setAllowCredentials(true);
		configuration.setMaxAge(3600L);

		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/**", configuration);
		return source;
	}
}
