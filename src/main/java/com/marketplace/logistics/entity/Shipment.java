package com.marketplace.logistics.entity;

import com.marketplace.common.entity.BaseEntity;
import com.marketplace.order.entity.SellerOrder;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "shipments")
@Getter
@Setter
@NoArgsConstructor
public class Shipment extends BaseEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(name = "id", nullable = false, updatable = false)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "seller_order_id", nullable = false)
	private SellerOrder sellerOrder;

	@Column(name = "carrier", nullable = false, length = 100)
	private String carrier;

	@Column(name = "tracking_number", nullable = false, length = 120)
	private String trackingNumber;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 30)
	private ShipmentStatus status = ShipmentStatus.SHIPPED;

	@Column(name = "shipped_at", nullable = false)
	private Instant shippedAt;

	@Column(name = "delivered_at")
	private Instant deliveredAt;
}
