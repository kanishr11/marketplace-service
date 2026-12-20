package com.marketplace.order.entity;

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
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "orders")
@Getter
@Setter
@NoArgsConstructor
public class Order extends BaseEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(name = "id", nullable = false, updatable = false)
	private UUID id;

	@Column(name = "order_number", nullable = false, unique = true, length = 40)
	private String orderNumber;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "customer_id", nullable = false)
	private User customer;

	@Column(name = "ship_full_name", nullable = false, length = 150)
	private String shipFullName;

	@Column(name = "ship_phone", nullable = false, length = 20)
	private String shipPhone;

	@Column(name = "ship_line1", nullable = false, length = 255)
	private String shipLine1;

	@Column(name = "ship_line2", length = 255)
	private String shipLine2;

	@Column(name = "ship_city", nullable = false, length = 100)
	private String shipCity;

	@Column(name = "ship_state", nullable = false, length = 100)
	private String shipState;

	@Column(name = "ship_postal_code", nullable = false, length = 20)
	private String shipPostalCode;

	@Column(name = "ship_country", nullable = false, length = 2)
	private String shipCountry;

	@Column(name = "subtotal", nullable = false, precision = 12, scale = 2)
	private BigDecimal subtotal;

	@Column(name = "delivery_charge", nullable = false, precision = 12, scale = 2)
	private BigDecimal deliveryCharge;

	@Column(name = "total", nullable = false, precision = 12, scale = 2)
	private BigDecimal total;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 30)
	private OrderStatus status = OrderStatus.PENDING_PAYMENT;
}
