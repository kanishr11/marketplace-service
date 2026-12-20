package com.marketplace.seller.dto;

import java.time.Instant;
import java.util.UUID;

public record SellerDocumentResponse(
		UUID id,
		String documentType,
		String documentNumber,
		String fileUrl,
		String fileName,
		String contentType,
		Instant createdAt
) {
}
