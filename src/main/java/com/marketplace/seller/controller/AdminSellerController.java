package com.marketplace.seller.controller;

import com.marketplace.seller.dto.SellerApplicationResponse;
import com.marketplace.seller.dto.SellerRejectRequest;
import com.marketplace.seller.dto.SellerSuspendRequest;
import com.marketplace.seller.entity.SellerStatus;
import com.marketplace.seller.service.SellerOnboardingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Admin Seller Approval", description = "Admin review and status management of seller applications")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasRole('ADMIN')")
@RestController
@RequestMapping("/api/v1/admin/sellers")
public class AdminSellerController {

	private final SellerOnboardingService onboardingService;

	public AdminSellerController(SellerOnboardingService onboardingService) {
		this.onboardingService = onboardingService;
	}

	@Operation(summary = "List seller applications")
	@GetMapping("/applications")
	public ResponseEntity<List<SellerApplicationResponse>> listApplications(
			@RequestParam(required = false) SellerStatus status
	) {
		return ResponseEntity.ok(onboardingService.listApplications(status));
	}

	@Operation(summary = "Get a single seller application")
	@GetMapping("/applications/{id}")
	public ResponseEntity<SellerApplicationResponse> getApplication(@PathVariable UUID id) {
		return ResponseEntity.ok(onboardingService.getApplication(id));
	}

	@Operation(summary = "Approve a seller application and grant ROLE_SELLER")
	@PostMapping("/applications/{id}/approve")
	public ResponseEntity<SellerApplicationResponse> approve(@PathVariable UUID id) {
		return ResponseEntity.ok(onboardingService.approve(id));
	}

	@Operation(summary = "Reject a seller application with reason")
	@PostMapping("/applications/{id}/reject")
	public ResponseEntity<SellerApplicationResponse> reject(
			@PathVariable UUID id,
			@Valid @RequestBody SellerRejectRequest request
	) {
		return ResponseEntity.ok(onboardingService.reject(id, request.reason()));
	}

	@Operation(summary = "Suspend a seller and remove ROLE_SELLER")
	@PostMapping("/applications/{id}/suspend")
	public ResponseEntity<SellerApplicationResponse> suspend(
			@PathVariable UUID id,
			@Valid @RequestBody(required = false) SellerSuspendRequest request
	) {
		String reason = request == null ? null : request.reason();
		return ResponseEntity.ok(onboardingService.suspend(id, reason));
	}
}
