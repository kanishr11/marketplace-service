package com.marketplace.catalogue.repository;

import com.marketplace.catalogue.entity.ProductVariant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductVariantRepository extends JpaRepository<ProductVariant, UUID> {

	boolean existsBySku(String sku);

	List<ProductVariant> findByProductIdOrderByCreatedAtAsc(UUID productId);

	@Query("""
			SELECT v FROM ProductVariant v
			JOIN FETCH v.product p
			JOIN FETCH p.sellerProfile sp
			WHERE v.id = :variantId
			""")
	Optional<ProductVariant> findWithProductAndSellerById(@Param("variantId") UUID variantId);

	@Query("""
			SELECT v FROM ProductVariant v
			JOIN v.product p
			WHERE p.sellerProfile.id = :sellerProfileId
			ORDER BY v.createdAt DESC
			""")
	Page<ProductVariant> findBySellerProfileId(@Param("sellerProfileId") UUID sellerProfileId, Pageable pageable);
}
