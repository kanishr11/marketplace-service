package com.marketplace.payment.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.razorpay")
@Getter
@Setter
public class RazorpayProperties {

	private String keyId;
	private String keySecret;
	private String webhookSecret;
	private String apiBaseUrl = "https://api.razorpay.com";
}
