package com.marketplace.category.service;

import com.marketplace.category.dto.BrandResponse;
import com.marketplace.category.dto.CategoryResponse;
import com.marketplace.category.dto.CreateBrandRequest;
import com.marketplace.category.dto.CreateCategoryRequest;
import com.marketplace.category.entity.Brand;
import com.marketplace.category.entity.Category;
import com.marketplace.category.repository.BrandRepository;
import com.marketplace.category.repository.CategoryRepository;
import com.marketplace.common.exception.ConflictException;
import com.marketplace.common.exception.ResourceNotFoundException;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CategoryService {

	private final CategoryRepository categoryRepository;
	private final BrandRepository brandRepository;

	public CategoryService(CategoryRepository categoryRepository, BrandRepository brandRepository) {
		this.categoryRepository = categoryRepository;
		this.brandRepository = brandRepository;
	}

	@Transactional
	public CategoryResponse createCategory(CreateCategoryRequest request) {
		Category parent = null;
		if (request.parentId() != null) {
			parent = categoryRepository.findById(request.parentId())
					.orElseThrow(() -> new ResourceNotFoundException("Parent category not found"));
		}
		String slug = uniqueCategorySlug(request.name());
		Category category = new Category();
		category.setParent(parent);
		category.setName(request.name().trim());
		category.setSlug(slug);
		category.setDescription(request.description() == null ? null : request.description().trim());
		category.setActive(true);
		return toCategoryResponse(categoryRepository.save(category));
	}

	@Transactional(readOnly = true)
	public List<CategoryResponse> listActiveCategories() {
		return categoryRepository.findByActiveTrueOrderByNameAsc().stream()
				.map(this::toCategoryResponse)
				.toList();
	}

	@Transactional
	public BrandResponse createBrand(CreateBrandRequest request) {
		if (brandRepository.existsByNameIgnoreCase(request.name().trim())) {
			throw new ConflictException("BRAND_ALREADY_EXISTS", "Brand already exists");
		}
		Brand brand = new Brand();
		brand.setName(request.name().trim());
		brand.setSlug(uniqueBrandSlug(request.name()));
		brand.setActive(true);
		return toBrandResponse(brandRepository.save(brand));
	}

	@Transactional(readOnly = true)
	public List<BrandResponse> listActiveBrands() {
		return brandRepository.findByActiveTrueOrderByNameAsc().stream()
				.map(this::toBrandResponse)
				.toList();
	}

	private CategoryResponse toCategoryResponse(Category c) {
		return new CategoryResponse(
				c.getId(),
				c.getParent() == null ? null : c.getParent().getId(),
				c.getName(),
				c.getSlug(),
				c.getDescription(),
				c.isActive()
		);
	}

	private BrandResponse toBrandResponse(Brand b) {
		return new BrandResponse(b.getId(), b.getName(), b.getSlug(), b.isActive());
	}

	private String uniqueCategorySlug(String name) {
		String base = slugify(name);
		String slug = base;
		int i = 1;
		while (categoryRepository.existsBySlug(slug)) {
			slug = base + "-" + i++;
		}
		return slug;
	}

	private String uniqueBrandSlug(String name) {
		String base = slugify(name);
		String slug = base;
		int i = 1;
		while (brandRepository.existsBySlug(slug)) {
			slug = base + "-" + i++;
		}
		return slug;
	}

	private static String slugify(String raw) {
		String base = raw.trim().toLowerCase(Locale.ROOT)
				.replaceAll("[^a-z0-9]+", "-")
				.replaceAll("^-|-$", "");
		return base.isEmpty() ? "item" : base;
	}
}
