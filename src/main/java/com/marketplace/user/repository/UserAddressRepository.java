package com.marketplace.user.repository;

import com.marketplace.user.entity.UserAddress;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserAddressRepository extends JpaRepository<UserAddress, UUID> {

	List<UserAddress> findByUserIdOrderByDefaultAddressDescCreatedAtDesc(UUID userId);

	Optional<UserAddress> findByIdAndUserId(UUID id, UUID userId);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("UPDATE UserAddress a SET a.defaultAddress = false WHERE a.user.id = :userId AND a.defaultAddress = true")
	int clearDefaultForUser(@Param("userId") UUID userId);
}
