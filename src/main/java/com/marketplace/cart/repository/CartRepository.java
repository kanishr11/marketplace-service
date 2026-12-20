package com.marketplace.cart.repository;

import com.marketplace.cart.entity.Cart;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CartRepository extends JpaRepository<Cart, UUID> {

	Optional<Cart> findByUserId(UUID userId);
}
