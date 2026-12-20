package com.marketplace.seller.controller;

import com.marketplace.seller.dto.SellerApplicationResponse;
import com.marketplace.seller.dto.SellerApplyRequest;
import com.marketplace.seller.dto.SellerDocumentRequest;
import com.marketplace.seller.dto.SellerDocumentResponse;
import com.marketplace.seller.service.SellerOnboardingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Seller Onboarding", description = "Customer seller application, document metadata, and status")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/seller")
public class SellerOnboardingController {

	private final SellerOnboardingService onboardingService;

	public SellerOnboardingController(SellerOnboardingService onboardingService) {
		this.onboardingService = onboardingService;
	}

	@Operation(summary = "Submit a seller application")
	@PostMapping("/apply")
	public ResponseEntity<SellerApplicationResponse> apply(@Valid @RequestBody SellerApplyRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(onboardingService.apply(request));
	}

	@Operation(summary = "Add seller document metadata to own application")
	@PostMapping("/documents")
	public ResponseEntity<SellerDocumentResponse> addDocument(@Valid @RequestBody SellerDocumentRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(onboardingService.addDocument(request));
	}

	@Operation(summary = "Get own seller application status")
	@GetMapping("/status")
	public ResponseEntity<SellerApplicationResponse> status() {
		return ResponseEntity.ok(onboardingService.getMyStatus());
	}
}
