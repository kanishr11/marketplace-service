package com.marketplace.inventory.entity;

import com.marketplace.catalogue.entity.ProductVariant;
import com.marketplace.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "product_inventory")
@Getter
@Setter
@NoArgsConstructor
public class ProductInventory extends BaseEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(name = "id", nullable = false, updatable = false)
	private UUID id;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "variant_id", nullable = false, unique = true)
	private ProductVariant variant;

	@Column(name = "quantity_on_hand", nullable = false)
	private int quantityOnHand = 0;

	@Column(name = "quantity_reserved", nullable = false)
	private int quantityReserved = 0;

	@Column(name = "low_stock_threshold", nullable = false)
	private int lowStockThreshold = 5;

	@Version
	@Column(name = "version", nullable = false)
	private long version = 0L;

	public int getAvailableQuantity() {
		return quantityOnHand - quantityReserved;
	}
}
