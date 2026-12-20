package com.marketplace.seller.dto;

import com.marketplace.common.validation.AllowedStorageUrl;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SellerDocumentRequest(
		@NotBlank @Size(max = 50) String documentType,
		@Size(max = 100) String documentNumber,
		@NotBlank @Size(max = 500) @AllowedStorageUrl String fileUrl,
		@NotBlank @Size(max = 255) String fileName,
		@Size(max = 100) String contentType
) {
}
