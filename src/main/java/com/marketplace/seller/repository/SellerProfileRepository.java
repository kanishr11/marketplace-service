package com.marketplace.seller.repository;

import com.marketplace.seller.entity.SellerProfile;
import com.marketplace.seller.entity.SellerStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SellerProfileRepository extends JpaRepository<SellerProfile, UUID> {

	Optional<SellerProfile> findByUserId(UUID userId);

	boolean existsByUserId(UUID userId);

	boolean existsByStoreSlug(String storeSlug);

	List<SellerProfile> findByStatusOrderByCreatedAtDesc(SellerStatus status);

	List<SellerProfile> findAllByOrderByCreatedAtDesc();
}
