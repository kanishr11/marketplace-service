package com.marketplace.seller.dto;

import com.marketplace.seller.entity.SellerStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record SellerApplicationResponse(
		UUID id,
		UUID userId,
		String storeName,
		String storeSlug,
		String businessName,
		String gstNumber,
		String panNumber,
		String description,
		String supportEmail,
		String supportPhone,
		SellerStatus status,
		String rejectionReason,
		Instant approvedAt,
		Instant suspendedAt,
		Instant createdAt,
		Instant updatedAt,
		List<SellerDocumentResponse> documents,
		List<SellerStatusHistoryResponse> statusHistory
) {
}
