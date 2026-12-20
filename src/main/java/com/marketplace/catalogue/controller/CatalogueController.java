package com.marketplace.catalogue.controller;

import com.marketplace.catalogue.dto.ProductDetailResponse;
import com.marketplace.catalogue.dto.ProductSummaryResponse;
import com.marketplace.catalogue.service.CatalogueService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Catalogue", description = "Public product browsing and detail with available stock")
@RestController
@RequestMapping("/api/v1/products")
public class CatalogueController {

	private final CatalogueService catalogueService;

	public CatalogueController(CatalogueService catalogueService) {
		this.catalogueService = catalogueService;
	}

	@Operation(summary = "Search and filter active products")
	@GetMapping
	public ResponseEntity<Page<ProductSummaryResponse>> search(
			@RequestParam(required = false) String q,
			@RequestParam(required = false) UUID categoryId,
			@RequestParam(required = false) UUID brandId,
			@PageableDefault(size = 20) Pageable pageable
	) {
		return ResponseEntity.ok(catalogueService.searchPublic(q, categoryId, brandId, pageable));
	}

	@Operation(summary = "Get active product detail including variants and available stock")
	@GetMapping("/{idOrSlug}")
	public ResponseEntity<ProductDetailResponse> detail(@PathVariable String idOrSlug) {
		return ResponseEntity.ok(catalogueService.getPublicProductDetail(idOrSlug));
	}
}
