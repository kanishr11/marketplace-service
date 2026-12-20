package com.marketplace.catalogue.controller;

import com.marketplace.catalogue.dto.CreateProductImageRequest;
import com.marketplace.catalogue.dto.CreateProductRequest;
import com.marketplace.catalogue.dto.CreateVariantRequest;
import com.marketplace.catalogue.dto.ProductDetailResponse;
import com.marketplace.catalogue.dto.ProductImageResponse;
import com.marketplace.catalogue.dto.ProductSummaryResponse;
import com.marketplace.catalogue.dto.ProductVariantResponse;
import com.marketplace.catalogue.service.CatalogueService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Seller Catalogue", description = "Seller product, variant, and image management")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasRole('SELLER')")
@RestController
@RequestMapping("/api/v1/seller/products")
public class SellerCatalogueController {

	private final CatalogueService catalogueService;

	public SellerCatalogueController(CatalogueService catalogueService) {
		this.catalogueService = catalogueService;
	}

	@Operation(summary = "Create a product for the current seller")
	@PostMapping
	public ResponseEntity<ProductDetailResponse> createProduct(@Valid @RequestBody CreateProductRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(catalogueService.createProduct(request));
	}

	@Operation(summary = "List own products")
	@GetMapping
	public ResponseEntity<Page<ProductSummaryResponse>> listOwnProducts(@PageableDefault(size = 20) Pageable pageable) {
		return ResponseEntity.ok(catalogueService.listOwnProducts(pageable));
	}

	@Operation(summary = "Add a variant to own product")
	@PostMapping("/{productId}/variants")
	public ResponseEntity<ProductVariantResponse> addVariant(
			@PathVariable UUID productId,
			@Valid @RequestBody CreateVariantRequest request
	) {
		return ResponseEntity.status(HttpStatus.CREATED).body(catalogueService.addVariant(productId, request));
	}

	@Operation(summary = "Add an image URL to own product")
	@PostMapping("/{productId}/images")
	public ResponseEntity<ProductImageResponse> addImage(
			@PathVariable UUID productId,
			@Valid @RequestBody CreateProductImageRequest request
	) {
		return ResponseEntity.status(HttpStatus.CREATED).body(catalogueService.addImage(productId, request));
	}
}
