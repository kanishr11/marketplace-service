package com.marketplace.payment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "payment_webhook_events")
@Getter
@Setter
@NoArgsConstructor
public class PaymentWebhookEvent {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(name = "id", nullable = false, updatable = false)
	private UUID id;

	@Column(name = "event_id", nullable = false, unique = true, length = 120)
	private String eventId;

	@Column(name = "event_type", nullable = false, length = 80)
	private String eventType;

	@Column(name = "payload", nullable = false)
	private String payload;

	@Column(name = "processed_at", nullable = false, updatable = false)
	private Instant processedAt;

	@PrePersist
	void onCreate() {
		if (processedAt == null) {
			processedAt = Instant.now();
		}
	}
}
