package com.marketplace.logistics.repository;

import com.marketplace.logistics.entity.ShipmentItem;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShipmentItemRepository extends JpaRepository<ShipmentItem, UUID> {
}
