package com.marketplace.cart.service;

import com.marketplace.cart.dto.WishlistItemRequest;
import com.marketplace.cart.dto.WishlistItemResponse;
import com.marketplace.cart.entity.Wishlist;
import com.marketplace.cart.entity.WishlistItem;
import com.marketplace.cart.repository.WishlistItemRepository;
import com.marketplace.cart.repository.WishlistRepository;
import com.marketplace.catalogue.entity.ProductStatus;
import com.marketplace.catalogue.entity.ProductVariant;
import com.marketplace.catalogue.repository.ProductVariantRepository;
import com.marketplace.common.exception.ResourceNotFoundException;
import com.marketplace.common.security.CurrentUser;
import com.marketplace.inventory.entity.ProductInventory;
import com.marketplace.inventory.repository.ProductInventoryRepository;
import com.marketplace.user.repository.UserRepository;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WishlistService {

	private final WishlistRepository wishlistRepository;
	private final WishlistItemRepository wishlistItemRepository;
	private final ProductVariantRepository variantRepository;
	private final ProductInventoryRepository inventoryRepository;
	private final UserRepository userRepository;
	private final CurrentUser currentUser;

	public WishlistService(
			WishlistRepository wishlistRepository,
			WishlistItemRepository wishlistItemRepository,
			ProductVariantRepository variantRepository,
			ProductInventoryRepository inventoryRepository,
			UserRepository userRepository,
			CurrentUser currentUser
	) {
		this.wishlistRepository = wishlistRepository;
		this.wishlistItemRepository = wishlistItemRepository;
		this.variantRepository = variantRepository;
		this.inventoryRepository = inventoryRepository;
		this.userRepository = userRepository;
		this.currentUser = currentUser;
	}

	@Transactional(readOnly = true)
	public List<WishlistItemResponse> listMine() {
		return wishlistRepository.findByUserId(currentUser.id())
				.map(this::toItemResponses)
				.orElse(List.of());
	}

	@Transactional
	public WishlistItemResponse addItem(WishlistItemRequest request) {
		Wishlist wishlist = getOrCreateWishlist(currentUser.id());
		ProductVariant variant = variantRepository.findWithProductAndSellerById(request.variantId())
				.orElseThrow(() -> new ResourceNotFoundException("Product variant not found"));

		WishlistItem item = wishlistItemRepository.findByWishlistIdAndVariantId(wishlist.getId(), variant.getId())
				.orElseGet(() -> {
					WishlistItem created = new WishlistItem();
					created.setWishlist(wishlist);
					created.setVariant(variant);
					return wishlistItemRepository.save(created);
				});

		int availableStock = inventoryRepository.findByVariantId(variant.getId())
				.map(ProductInventory::getAvailableQuantity)
				.orElse(0);
		return toResponse(item, availableStock);
	}

	@Transactional
	public void removeItem(UUID itemId) {
		WishlistItem item = wishlistItemRepository.findByIdAndWishlistUserId(itemId, currentUser.id())
				.orElseThrow(() -> new ResourceNotFoundException("Wishlist item not found"));
		wishlistItemRepository.delete(item);
	}

	private Wishlist getOrCreateWishlist(UUID userId) {
		return wishlistRepository.findByUserId(userId).orElseGet(() -> {
			Wishlist w = new Wishlist();
			w.setUser(userRepository.getReferenceById(userId));
			return wishlistRepository.save(w);
		});
	}

	private List<WishlistItemResponse> toItemResponses(Wishlist wishlist) {
		List<WishlistItem> items = wishlistItemRepository.findDetailedByWishlistId(wishlist.getId());
		List<UUID> variantIds = items.stream().map(i -> i.getVariant().getId()).toList();
		Map<UUID, Integer> stockMap = variantIds.isEmpty()
				? Map.of()
				: inventoryRepository.findByVariantIdIn(variantIds).stream()
						.collect(Collectors.toMap(pi -> pi.getVariant().getId(), ProductInventory::getAvailableQuantity));

		return items.stream()
				.map(i -> toResponse(i, stockMap.getOrDefault(i.getVariant().getId(), 0)))
				.toList();
	}

	private WishlistItemResponse toResponse(WishlistItem item, int availableStock) {
		ProductVariant v = item.getVariant();
		boolean available = v.isActive()
				&& v.getProduct().getStatus() == ProductStatus.ACTIVE
				&& availableStock > 0;
		return new WishlistItemResponse(
				item.getId(),
				v.getId(),
				v.getProduct().getId(),
				v.getProduct().getTitle(),
				v.getTitle(),
				v.getSku(),
				v.getPrice(),
				available,
				item.getCreatedAt()
		);
	}
}
