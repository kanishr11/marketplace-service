package com.marketplace.seller.entity;

import com.marketplace.common.entity.BaseEntity;
import com.marketplace.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "seller_profiles")
@Getter
@Setter
@NoArgsConstructor
public class SellerProfile extends BaseEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(name = "id", nullable = false, updatable = false)
	private UUID id;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false, unique = true)
	private User user;

	@Column(name = "store_name", nullable = false, length = 150)
	private String storeName;

	@Column(name = "store_slug", nullable = false, unique = true, length = 160)
	private String storeSlug;

	@Column(name = "business_name", nullable = false, length = 200)
	private String businessName;

	@Column(name = "gst_number", length = 30)
	private String gstNumber;

	@Column(name = "pan_number", length = 20)
	private String panNumber;

	@Column(name = "description")
	private String description;

	@Column(name = "support_email", length = 255)
	private String supportEmail;

	@Column(name = "support_phone", length = 20)
	private String supportPhone;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 30)
	private SellerStatus status = SellerStatus.PENDING;

	@Column(name = "rejection_reason", length = 500)
	private String rejectionReason;

	@Column(name = "approved_at")
	private Instant approvedAt;

	@Column(name = "suspended_at")
	private Instant suspendedAt;
}
