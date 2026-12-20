package com.marketplace.order.repository;

import com.marketplace.order.entity.SellerOrder;
import com.marketplace.order.entity.SellerOrderStatus;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SellerOrderRepository extends JpaRepository<SellerOrder, UUID> {

	@Query("""
			SELECT so FROM SellerOrder so
			JOIN FETCH so.sellerProfile sp
			WHERE so.order.id = :orderId
			ORDER BY so.createdAt ASC
			""")
	List<SellerOrder> findWithSellerByOrderId(@Param("orderId") UUID orderId);

	@Query(
			value = """
					SELECT so FROM SellerOrder so
					JOIN FETCH so.order o
					JOIN FETCH so.sellerProfile sp
					WHERE sp.id = :sellerProfileId
					  AND so.status <> :excludedStatus
					ORDER BY so.createdAt DESC
					""",
			countQuery = """
					SELECT COUNT(so) FROM SellerOrder so
					WHERE so.sellerProfile.id = :sellerProfileId
					  AND so.status <> :excludedStatus
					"""
	)
	Page<SellerOrder> findVisibleForSeller(
			@Param("sellerProfileId") UUID sellerProfileId,
			@Param("excludedStatus") SellerOrderStatus excludedStatus,
			Pageable pageable
	);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			SELECT so FROM SellerOrder so
			JOIN FETCH so.order o
			JOIN FETCH so.sellerProfile sp
			WHERE so.id = :id AND sp.id = :sellerProfileId
			""")
	Optional<SellerOrder> findByIdAndSellerProfileIdForUpdate(
			@Param("id") UUID id,
			@Param("sellerProfileId") UUID sellerProfileId
	);
}
