package com.marketplace.catalogue.repository;

import com.marketplace.catalogue.entity.Product;
import com.marketplace.catalogue.entity.ProductStatus;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, UUID> {

	boolean existsBySlug(String slug);

	Optional<Product> findBySlugAndStatus(String slug, ProductStatus status);

	Optional<Product> findByIdAndStatus(UUID id, ProductStatus status);

	Page<Product> findBySellerProfileId(UUID sellerProfileId, Pageable pageable);

	@Query("""
			SELECT p FROM Product p
			WHERE p.status = 'ACTIVE'
			  AND (:categoryId IS NULL OR p.category.id = :categoryId)
			  AND (:brandId IS NULL OR p.brand.id = :brandId)
			  AND (:q IS NULL OR LOWER(p.title) LIKE LOWER(CONCAT('%', :q, '%')))
			""")
	Page<Product> searchActive(
			@Param("q") String q,
			@Param("categoryId") UUID categoryId,
			@Param("brandId") UUID brandId,
			Pageable pageable
	);
}
