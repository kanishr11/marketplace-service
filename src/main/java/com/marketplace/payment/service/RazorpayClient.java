package com.marketplace.payment.service;

import com.marketplace.common.exception.BusinessRuleException;
import com.marketplace.payment.config.RazorpayProperties;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Minimal Razorpay REST client using JDK HttpClient.
 * Never logs API keys or secrets.
 */
@Component
public class RazorpayClient {

	private final RazorpayProperties properties;
	private final ObjectMapper objectMapper;
	private final HttpClient httpClient;

	public RazorpayClient(RazorpayProperties properties, ObjectMapper objectMapper) {
		this.properties = properties;
		this.objectMapper = objectMapper;
		this.httpClient = HttpClient.newBuilder()
				.connectTimeout(Duration.ofSeconds(10))
				.build();
	}

	public String createOrder(long amountInPaise, String currency, String receipt) {
		if (properties.getKeyId() == null || properties.getKeyId().isBlank()
				|| properties.getKeySecret() == null || properties.getKeySecret().isBlank()) {
			throw new BusinessRuleException("RAZORPAY_NOT_CONFIGURED", "Razorpay credentials are not configured");
		}

		String auth = Base64.getEncoder().encodeToString(
				(properties.getKeyId() + ":" + properties.getKeySecret()).getBytes(StandardCharsets.UTF_8)
		);
		String body = objectMapper.writeValueAsString(Map.of(
				"amount", amountInPaise,
				"currency", currency,
				"receipt", receipt
		));

		HttpRequest request = HttpRequest.newBuilder()
				.uri(URI.create(properties.getApiBaseUrl() + "/v1/orders"))
				.timeout(Duration.ofSeconds(15))
				.header("Authorization", "Basic " + auth)
				.header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
				.build();

		try {
			HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
			if (response.statusCode() < 200 || response.statusCode() >= 300) {
				throw new BusinessRuleException("RAZORPAY_ORDER_FAILED", "Failed to create Razorpay order (HTTP " + response.statusCode() + ")");
			}
			JsonNode json = objectMapper.readTree(response.body());
			String razorpayOrderId = json.path("id").asString("");
			if (razorpayOrderId.isBlank()) {
				throw new BusinessRuleException("RAZORPAY_ORDER_FAILED", "Razorpay response missing order id");
			}
			return razorpayOrderId;
		} catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new BusinessRuleException("RAZORPAY_ORDER_FAILED", "Razorpay order creation interrupted");
		} catch (IOException ex) {
			throw new BusinessRuleException("RAZORPAY_ORDER_FAILED", "Could not reach Razorpay API");
		}
	}
}
