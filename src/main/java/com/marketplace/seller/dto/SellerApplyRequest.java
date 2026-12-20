package com.marketplace.seller.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SellerApplyRequest(
		@NotBlank @Size(max = 150) String storeName,
		@NotBlank @Size(max = 200) String businessName,
		@Size(max = 30) String gstNumber,
		@Size(max = 20) String panNumber,
		@Size(max = 2000) String description,
		@Email @Size(max = 255) String supportEmail,
		@Size(max = 20) String supportPhone
) {
}
