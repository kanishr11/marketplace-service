package com.marketplace.order.repository;

import com.marketplace.order.entity.OrderItem;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderItemRepository extends JpaRepository<OrderItem, UUID> {

	List<OrderItem> findBySellerOrderIdOrderByCreatedAtAsc(UUID sellerOrderId);

	List<OrderItem> findBySellerOrderIdInOrderByCreatedAtAsc(Collection<UUID> sellerOrderIds);
}
