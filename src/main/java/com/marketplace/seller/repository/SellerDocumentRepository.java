package com.marketplace.seller.repository;

import com.marketplace.seller.entity.SellerDocument;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SellerDocumentRepository extends JpaRepository<SellerDocument, UUID> {

	List<SellerDocument> findBySellerProfileIdOrderByCreatedAtDesc(UUID sellerProfileId);
}
