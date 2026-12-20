package com.marketplace.category.controller;

import com.marketplace.category.dto.BrandResponse;
import com.marketplace.category.dto.CategoryResponse;
import com.marketplace.category.dto.CreateBrandRequest;
import com.marketplace.category.dto.CreateCategoryRequest;
import com.marketplace.category.service.CategoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Categories & Brands", description = "Public catalogue taxonomy and admin creation")
@RestController
@RequestMapping("/api/v1")
public class CategoryController {

	private final CategoryService categoryService;

	public CategoryController(CategoryService categoryService) {
		this.categoryService = categoryService;
	}

	@Operation(summary = "List active categories")
	@GetMapping("/categories")
	public ResponseEntity<List<CategoryResponse>> listCategories() {
		return ResponseEntity.ok(categoryService.listActiveCategories());
	}

	@Operation(summary = "List active brands")
	@GetMapping("/brands")
	public ResponseEntity<List<BrandResponse>> listBrands() {
		return ResponseEntity.ok(categoryService.listActiveBrands());
	}

	@Operation(summary = "Create a category (ADMIN)", security = @SecurityRequirement(name = "bearerAuth"))
	@PreAuthorize("hasRole('ADMIN')")
	@PostMapping("/admin/categories")
	public ResponseEntity<CategoryResponse> createCategory(@Valid @RequestBody CreateCategoryRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(categoryService.createCategory(request));
	}

	@Operation(summary = "Create a brand (ADMIN)", security = @SecurityRequirement(name = "bearerAuth"))
	@PreAuthorize("hasRole('ADMIN')")
	@PostMapping("/admin/brands")
	public ResponseEntity<BrandResponse> createBrand(@Valid @RequestBody CreateBrandRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(categoryService.createBrand(request));
	}
}
