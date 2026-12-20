package com.marketplace.catalogue.service;

import com.marketplace.catalogue.dto.CreateProductImageRequest;
import com.marketplace.catalogue.dto.CreateProductRequest;
import com.marketplace.catalogue.dto.CreateVariantRequest;
import com.marketplace.catalogue.dto.ProductDetailResponse;
import com.marketplace.catalogue.dto.ProductImageResponse;
import com.marketplace.catalogue.dto.ProductSummaryResponse;
import com.marketplace.catalogue.dto.ProductVariantResponse;
import com.marketplace.catalogue.entity.Product;
import com.marketplace.catalogue.entity.ProductImage;
import com.marketplace.catalogue.entity.ProductStatus;
import com.marketplace.catalogue.entity.ProductVariant;
import com.marketplace.catalogue.repository.ProductImageRepository;
import com.marketplace.catalogue.repository.ProductRepository;
import com.marketplace.catalogue.repository.ProductVariantRepository;
import com.marketplace.category.entity.Brand;
import com.marketplace.category.entity.Category;
import com.marketplace.category.repository.BrandRepository;
import com.marketplace.category.repository.CategoryRepository;
import com.marketplace.common.exception.ConflictException;
import com.marketplace.common.exception.ResourceNotFoundException;
import com.marketplace.common.security.CurrentUser;
import com.marketplace.inventory.entity.ProductInventory;
import com.marketplace.inventory.repository.ProductInventoryRepository;
import com.marketplace.seller.entity.SellerProfile;
import com.marketplace.seller.entity.SellerStatus;
import com.marketplace.seller.repository.SellerProfileRepository;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogueService {

	private final ProductRepository productRepository;
	private final ProductVariantRepository variantRepository;
	private final ProductImageRepository imageRepository;
	private final CategoryRepository categoryRepository;
	private final BrandRepository brandRepository;
	private final SellerProfileRepository sellerProfileRepository;
	private final ProductInventoryRepository inventoryRepository;
	private final CurrentUser currentUser;

	public CatalogueService(
			ProductRepository productRepository,
			ProductVariantRepository variantRepository,
			ProductImageRepository imageRepository,
			CategoryRepository categoryRepository,
			BrandRepository brandRepository,
			SellerProfileRepository sellerProfileRepository,
			ProductInventoryRepository inventoryRepository,
			CurrentUser currentUser
	) {
		this.productRepository = productRepository;
		this.variantRepository = variantRepository;
		this.imageRepository = imageRepository;
		this.categoryRepository = categoryRepository;
		this.brandRepository = brandRepository;
		this.sellerProfileRepository = sellerProfileRepository;
		this.inventoryRepository = inventoryRepository;
		this.currentUser = currentUser;
	}

	@Transactional
	public ProductDetailResponse createProduct(CreateProductRequest request) {
		SellerProfile seller = requireApprovedSeller();
		Category category = categoryRepository.findById(request.categoryId())
				.orElseThrow(() -> new ResourceNotFoundException("Category not found"));
		Brand brand = null;
		if (request.brandId() != null) {
			brand = brandRepository.findById(request.brandId())
					.orElseThrow(() -> new ResourceNotFoundException("Brand not found"));
		}

		Product product = new Product();
		product.setSellerProfile(seller);
		product.setCategory(category);
		product.setBrand(brand);
		product.setTitle(request.title().trim());
		product.setSlug(uniqueProductSlug(request.title()));
		product.setDescription(request.description() == null ? null : request.description().trim());
		product.setStatus(ProductStatus.ACTIVE);
		return toDetailResponse(productRepository.save(product));
	}

	@Transactional
	public ProductVariantResponse addVariant(UUID productId, CreateVariantRequest request) {
		SellerProfile seller = requireApprovedSeller();
		Product product = requireOwnedProduct(productId, seller.getId());
		String sku = request.sku().trim().toUpperCase(Locale.ROOT);
		if (variantRepository.existsBySku(sku)) {
			throw new ConflictException("SKU_ALREADY_EXISTS", "SKU already exists");
		}
		ProductVariant variant = new ProductVariant();
		variant.setProduct(product);
		variant.setSku(sku);
		variant.setTitle(request.title().trim());
		variant.setPrice(request.price());
		variant.setMrp(request.mrp());
		variant.setAttributes(request.attributes());
		variant.setActive(true);
		ProductVariant saved = variantRepository.save(variant);
		return toVariantResponse(saved, 0);
	}

	@Transactional
	public ProductImageResponse addImage(UUID productId, CreateProductImageRequest request) {
		SellerProfile seller = requireApprovedSeller();
		Product product = requireOwnedProduct(productId, seller.getId());
		ProductImage image = new ProductImage();
		image.setProduct(product);
		image.setImageUrl(request.imageUrl().trim());
		image.setAltText(request.altText() == null ? null : request.altText().trim());
		image.setSortOrder(request.sortOrder());
		image.setPrimary(request.primary());
		ProductImage saved = imageRepository.save(image);
		return new ProductImageResponse(saved.getId(), saved.getImageUrl(), saved.getAltText(), saved.getSortOrder(), saved.isPrimary());
	}

	@Transactional(readOnly = true)
	public Page<ProductSummaryResponse> listOwnProducts(Pageable pageable) {
		SellerProfile seller = requireApprovedSeller();
		return productRepository.findBySellerProfileId(seller.getId(), pageable).map(this::toSummaryResponse);
	}

	@Transactional(readOnly = true)
	public Page<ProductSummaryResponse> searchPublic(String q, UUID categoryId, UUID brandId, Pageable pageable) {
		String query = (q == null || q.isBlank()) ? null : q.trim();
		return productRepository.searchActive(query, categoryId, brandId, pageable).map(this::toSummaryResponse);
	}

	@Transactional(readOnly = true)
	public ProductDetailResponse getPublicProductDetail(String idOrSlug) {
		Product product;
		try {
			UUID id = UUID.fromString(idOrSlug);
			product = productRepository.findByIdAndStatus(id, ProductStatus.ACTIVE)
					.orElseThrow(() -> new ResourceNotFoundException("Product not found"));
		} catch (IllegalArgumentException ex) {
			product = productRepository.findBySlugAndStatus(idOrSlug, ProductStatus.ACTIVE)
					.orElseThrow(() -> new ResourceNotFoundException("Product not found"));
		}
		return toDetailResponse(product);
	}

	private ProductDetailResponse toDetailResponse(Product product) {
		List<ProductVariant> variants = variantRepository.findByProductIdOrderByCreatedAtAsc(product.getId());
		List<UUID> variantIds = variants.stream().map(ProductVariant::getId).toList();
		Map<UUID, Integer> availableByVariant = variantIds.isEmpty()
				? Map.of()
				: inventoryRepository.findByVariantIdIn(variantIds).stream()
						.collect(Collectors.toMap(
								pi -> pi.getVariant().getId(),
								ProductInventory::getAvailableQuantity
						));

		List<ProductVariantResponse> variantResponses = variants.stream()
				.map(v -> toVariantResponse(v, availableByVariant.getOrDefault(v.getId(), 0)))
				.toList();

		List<ProductImageResponse> imageResponses = imageRepository
				.findByProductIdOrderBySortOrderAscCreatedAtAsc(product.getId()).stream()
				.map(img -> new ProductImageResponse(img.getId(), img.getImageUrl(), img.getAltText(), img.getSortOrder(), img.isPrimary()))
				.toList();

		return new ProductDetailResponse(
				product.getId(),
				product.getSellerProfile().getId(),
				product.getCategory().getId(),
				product.getBrand() == null ? null : product.getBrand().getId(),
				product.getTitle(),
				product.getSlug(),
				product.getDescription(),
				product.getStatus(),
				product.getCreatedAt(),
				product.getUpdatedAt(),
				variantResponses,
				imageResponses
		);
	}

	private ProductVariantResponse toVariantResponse(ProductVariant v, int availableStock) {
		return new ProductVariantResponse(
				v.getId(), v.getSku(), v.getTitle(), v.getPrice(), v.getMrp(),
				v.getAttributes(), v.isActive(), availableStock
		);
	}

	private ProductSummaryResponse toSummaryResponse(Product p) {
		return new ProductSummaryResponse(
				p.getId(), p.getCategory().getId(), p.getBrand() == null ? null : p.getBrand().getId(),
				p.getTitle(), p.getSlug(), p.getStatus()
		);
	}

	private SellerProfile requireApprovedSeller() {
		SellerProfile seller = sellerProfileRepository.findByUserId(currentUser.id())
				.orElseThrow(() -> new ResourceNotFoundException("Seller profile not found"));
		if (seller.getStatus() != SellerStatus.APPROVED) {
			throw new AccessDeniedException("Seller account is not approved");
		}
		return seller;
	}

	private Product requireOwnedProduct(UUID productId, UUID sellerProfileId) {
		Product product = productRepository.findById(productId)
				.orElseThrow(() -> new ResourceNotFoundException("Product not found"));
		if (!product.getSellerProfile().getId().equals(sellerProfileId)) {
			throw new AccessDeniedException("You do not own this product");
		}
		return product;
	}

	private String uniqueProductSlug(String title) {
		String base = title.trim().toLowerCase(Locale.ROOT)
				.replaceAll("[^a-z0-9]+", "-")
				.replaceAll("^-|-$", "");
		if (base.isEmpty()) {
			base = "product";
		}
		if (base.length() > 200) {
			base = base.substring(0, 200);
		}
		String slug = base;
		int i = 1;
		while (productRepository.existsBySlug(slug)) {
			slug = base + "-" + i++;
		}
		return slug;
	}
}
