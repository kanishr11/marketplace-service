package com.marketplace.inventory.repository;

import com.marketplace.inventory.entity.ProductInventory;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductInventoryRepository extends JpaRepository<ProductInventory, UUID> {

	Optional<ProductInventory> findByVariantId(UUID variantId);

	List<ProductInventory> findByVariantIdIn(Collection<UUID> variantIds);

	@Query(
			value = """
					SELECT pi FROM ProductInventory pi
					JOIN FETCH pi.variant v
					JOIN FETCH v.product p
					WHERE p.sellerProfile.id = :sellerProfileId
					ORDER BY v.createdAt DESC
					""",
			countQuery = """
					SELECT COUNT(pi) FROM ProductInventory pi
					JOIN pi.variant v
					JOIN v.product p
					WHERE p.sellerProfile.id = :sellerProfileId
					"""
	)
	Page<ProductInventory> findBySellerProfileId(@Param("sellerProfileId") UUID sellerProfileId, Pageable pageable);

	@Query("""
			SELECT pi FROM ProductInventory pi
			JOIN FETCH pi.variant v
			JOIN FETCH v.product p
			WHERE p.sellerProfile.id = :sellerProfileId
			  AND (pi.quantityOnHand - pi.quantityReserved) <= pi.lowStockThreshold
			ORDER BY (pi.quantityOnHand - pi.quantityReserved) ASC
			""")
	List<ProductInventory> findLowStockBySellerProfileId(@Param("sellerProfileId") UUID sellerProfileId);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("""
			UPDATE ProductInventory pi
			SET pi.quantityReserved = pi.quantityReserved + :qty,
			    pi.version = pi.version + 1,
			    pi.updatedAt = :now
			WHERE pi.variant.id = :variantId
			  AND (pi.quantityOnHand - pi.quantityReserved) >= :qty
			""")
	int tryReserve(@Param("variantId") UUID variantId, @Param("qty") int qty, @Param("now") Instant now);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("""
			UPDATE ProductInventory pi
			SET pi.quantityReserved = pi.quantityReserved - :qty,
			    pi.version = pi.version + 1,
			    pi.updatedAt = :now
			WHERE pi.variant.id = :variantId
			  AND pi.quantityReserved >= :qty
			""")
	int releaseReserved(@Param("variantId") UUID variantId, @Param("qty") int qty, @Param("now") Instant now);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("""
			UPDATE ProductInventory pi
			SET pi.quantityOnHand = pi.quantityOnHand - :qty,
			    pi.quantityReserved = pi.quantityReserved - :qty,
			    pi.version = pi.version + 1,
			    pi.updatedAt = :now
			WHERE pi.variant.id = :variantId
			  AND pi.quantityReserved >= :qty
			  AND pi.quantityOnHand >= :qty
			""")
	int confirmReservedSale(@Param("variantId") UUID variantId, @Param("qty") int qty, @Param("now") Instant now);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("""
			UPDATE ProductInventory pi
			SET pi.quantityOnHand = pi.quantityOnHand + :qty,
			    pi.version = pi.version + 1,
			    pi.updatedAt = :now
			WHERE pi.variant.id = :variantId
			""")
	int restock(@Param("variantId") UUID variantId, @Param("qty") int qty, @Param("now") Instant now);
}
