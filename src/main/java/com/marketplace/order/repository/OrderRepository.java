package com.marketplace.order.repository;

import com.marketplace.order.entity.Order;
import com.marketplace.order.entity.OrderStatus;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderRepository extends JpaRepository<Order, UUID> {

	Page<Order> findByCustomerIdOrderByCreatedAtDesc(UUID customerId, Pageable pageable);

	Page<Order> findByStatusOrderByCreatedAtDesc(OrderStatus status, Pageable pageable);

	Page<Order> findAllByOrderByCreatedAtDesc(Pageable pageable);

	Optional<Order> findByIdAndCustomerId(UUID id, UUID customerId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT o FROM Order o WHERE o.id = :id")
	Optional<Order> findByIdForUpdate(@Param("id") UUID id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT o FROM Order o WHERE o.id = :id AND o.customer.id = :customerId")
	Optional<Order> findByIdAndCustomerIdForUpdate(@Param("id") UUID id, @Param("customerId") UUID customerId);

	@Query("""
			SELECT DISTINCT o.id FROM Order o
			JOIN SellerOrder so ON so.order.id = o.id
			JOIN OrderItem oi ON oi.sellerOrder.id = so.id
			JOIN StockReservation sr ON sr.id = oi.reservationId
			WHERE o.status = :status
			  AND sr.status = 'ACTIVE'
			  AND sr.expiresAt <= :now
			""")
	List<UUID> findExpiredPendingOrderIds(@Param("status") OrderStatus status, @Param("now") Instant now);
}
