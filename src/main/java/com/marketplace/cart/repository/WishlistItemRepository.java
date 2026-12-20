package com.marketplace.cart.repository;

import com.marketplace.cart.entity.WishlistItem;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WishlistItemRepository extends JpaRepository<WishlistItem, UUID> {

	@Query("""
			SELECT wi FROM WishlistItem wi
			JOIN FETCH wi.variant v
			JOIN FETCH v.product p
			WHERE wi.wishlist.id = :wishlistId
			ORDER BY wi.createdAt DESC
			""")
	List<WishlistItem> findDetailedByWishlistId(@Param("wishlistId") UUID wishlistId);

	Optional<WishlistItem> findByWishlistIdAndVariantId(UUID wishlistId, UUID variantId);

	Optional<WishlistItem> findByIdAndWishlistUserId(UUID itemId, UUID userId);
}
