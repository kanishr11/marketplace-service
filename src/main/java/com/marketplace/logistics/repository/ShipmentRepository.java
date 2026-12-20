package com.marketplace.logistics.repository;

import com.marketplace.logistics.entity.Shipment;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShipmentRepository extends JpaRepository<Shipment, UUID> {

	Optional<Shipment> findFirstBySellerOrderIdOrderByCreatedAtDesc(UUID sellerOrderId);

	List<Shipment> findBySellerOrderIdInOrderByCreatedAtAsc(Collection<UUID> sellerOrderIds);
}
