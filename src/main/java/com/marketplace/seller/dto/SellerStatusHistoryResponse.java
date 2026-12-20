package com.marketplace.seller.dto;

import com.marketplace.seller.entity.SellerStatus;
import java.time.Instant;
import java.util.UUID;

public record SellerStatusHistoryResponse(
		UUID id,
		SellerStatus fromStatus,
		SellerStatus toStatus,
		String reason,
		UUID changedBy,
		Instant createdAt
) {
}
