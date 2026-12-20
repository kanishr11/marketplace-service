package com.marketplace.payment.service;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

@Component
public class RazorpaySignatureVerifier {

	private static final String HMAC_SHA256 = "HmacSHA256";

	public boolean isValidSignature(String rawBody, String signatureHeader, String webhookSecret) {
		if (rawBody == null || signatureHeader == null || signatureHeader.isBlank()
				|| webhookSecret == null || webhookSecret.isBlank()) {
			return false;
		}
		String expectedHex = computeHmacSha256Hex(rawBody, webhookSecret);
		byte[] expected = expectedHex.getBytes(StandardCharsets.UTF_8);
		byte[] actual = signatureHeader.trim().toLowerCase(java.util.Locale.ROOT).getBytes(StandardCharsets.UTF_8);
		return MessageDigest.isEqual(expected, actual);
	}

	public String computeHmacSha256Hex(String payload, String secret) {
		try {
			Mac mac = Mac.getInstance(HMAC_SHA256);
			mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_SHA256));
			byte[] digest = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest);
		} catch (NoSuchAlgorithmException | InvalidKeyException ex) {
			throw new IllegalStateException("Could not compute HMAC-SHA256 signature", ex);
		}
	}
}
