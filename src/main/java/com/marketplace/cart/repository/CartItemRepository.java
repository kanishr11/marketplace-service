package com.marketplace.cart.repository;

import com.marketplace.cart.entity.CartItem;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CartItemRepository extends JpaRepository<CartItem, UUID> {

	@Query("""
			SELECT ci FROM CartItem ci
			JOIN FETCH ci.variant v
			JOIN FETCH v.product p
			JOIN FETCH p.sellerProfile sp
			WHERE ci.cart.id = :cartId
			ORDER BY ci.createdAt ASC
			""")
	List<CartItem> findDetailedByCartId(@Param("cartId") UUID cartId);

	Optional<CartItem> findByCartIdAndVariantId(UUID cartId, UUID variantId);

	Optional<CartItem> findByIdAndCartUserId(UUID itemId, UUID userId);

	void deleteByCartId(UUID cartId);
}
