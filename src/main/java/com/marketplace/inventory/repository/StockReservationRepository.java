package com.marketplace.inventory.repository;

import com.marketplace.inventory.entity.StockReservation;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StockReservationRepository extends JpaRepository<StockReservation, UUID> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT sr FROM StockReservation sr JOIN FETCH sr.variant WHERE sr.id = :id")
	Optional<StockReservation> findByIdForUpdate(@Param("id") UUID id);
}
