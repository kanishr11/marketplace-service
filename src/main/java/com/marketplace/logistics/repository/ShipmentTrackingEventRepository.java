package com.marketplace.logistics.repository;

import com.marketplace.logistics.entity.ShipmentTrackingEvent;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShipmentTrackingEventRepository extends JpaRepository<ShipmentTrackingEvent, UUID> {

	List<ShipmentTrackingEvent> findByShipmentIdInOrderByCreatedAtAsc(Collection<UUID> shipmentIds);
}
