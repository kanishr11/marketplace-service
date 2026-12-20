package com.marketplace.cart.service;

import com.marketplace.cart.dto.AddCartItemRequest;
import com.marketplace.cart.dto.CartItemResponse;
import com.marketplace.cart.dto.CartResponse;
import com.marketplace.cart.dto.UpdateCartItemRequest;
import com.marketplace.cart.entity.Cart;
import com.marketplace.cart.entity.CartItem;
import com.marketplace.cart.repository.CartItemRepository;
import com.marketplace.cart.repository.CartRepository;
import com.marketplace.catalogue.entity.ProductStatus;
import com.marketplace.catalogue.entity.ProductVariant;
import com.marketplace.catalogue.repository.ProductVariantRepository;
import com.marketplace.common.exception.BusinessRuleException;
import com.marketplace.common.exception.ResourceNotFoundException;
import com.marketplace.common.security.CurrentUser;
import com.marketplace.inventory.entity.ProductInventory;
import com.marketplace.inventory.repository.ProductInventoryRepository;
import com.marketplace.user.repository.UserRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CartService {

	private final CartRepository cartRepository;
	private final CartItemRepository cartItemRepository;
	private final ProductVariantRepository variantRepository;
	private final ProductInventoryRepository inventoryRepository;
	private final UserRepository userRepository;
	private final CurrentUser currentUser;

	public CartService(
			CartRepository cartRepository,
			CartItemRepository cartItemRepository,
			ProductVariantRepository variantRepository,
			ProductInventoryRepository inventoryRepository,
			UserRepository userRepository,
			CurrentUser currentUser
	) {
		this.cartRepository = cartRepository;
		this.cartItemRepository = cartItemRepository;
		this.variantRepository = variantRepository;
		this.inventoryRepository = inventoryRepository;
		this.userRepository = userRepository;
		this.currentUser = currentUser;
	}

	@Transactional(readOnly = true)
	public CartResponse getMyCart() {
		return cartRepository.findByUserId(currentUser.id())
				.map(this::buildCartResponse)
				.orElseGet(() -> new CartResponse(null, List.of(), BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP), false));
	}

	@Transactional
	public CartResponse addItem(AddCartItemRequest request) {
		Cart cart = getOrCreateCart(currentUser.id());
		ProductVariant variant = requireActiveVariant(request.variantId());
		CartItem existing = cartItemRepository.findByCartIdAndVariantId(cart.getId(), variant.getId()).orElse(null);
		int targetQty = existing == null ? request.quantity() : existing.getQuantity() + request.quantity();
		assertStockAvailable(variant.getId(), targetQty);

		if (existing == null) {
			CartItem created = new CartItem();
			created.setCart(cart);
			created.setVariant(variant);
			created.setQuantity(targetQty);
			cartItemRepository.save(created);
		} else {
			existing.setQuantity(targetQty);
			cartItemRepository.save(existing);
		}
		return buildCartResponse(cart);
	}

	@Transactional
	public CartResponse updateItemQuantity(UUID itemId, UpdateCartItemRequest request) {
		CartItem item = cartItemRepository.findByIdAndCartUserId(itemId, currentUser.id())
				.orElseThrow(() -> new ResourceNotFoundException("Cart item not found"));
		ProductVariant variant = requireActiveVariant(item.getVariant().getId());
		assertStockAvailable(variant.getId(), request.quantity());
		item.setQuantity(request.quantity());
		cartItemRepository.save(item);
		return buildCartResponse(item.getCart());
	}

	@Transactional
	public CartResponse removeItem(UUID itemId) {
		CartItem item = cartItemRepository.findByIdAndCartUserId(itemId, currentUser.id())
				.orElseThrow(() -> new ResourceNotFoundException("Cart item not found"));
		Cart cart = item.getCart();
		cartItemRepository.delete(item);
		return buildCartResponse(cart);
	}

	private Cart getOrCreateCart(UUID userId) {
		return cartRepository.findByUserId(userId).orElseGet(() -> {
			Cart c = new Cart();
			c.setUser(userRepository.getReferenceById(userId));
			return cartRepository.save(c);
		});
	}

	private ProductVariant requireActiveVariant(UUID variantId) {
		ProductVariant variant = variantRepository.findWithProductAndSellerById(variantId)
				.orElseThrow(() -> new ResourceNotFoundException("Product variant not found"));
		if (!variant.isActive() || variant.getProduct().getStatus() != ProductStatus.ACTIVE) {
			throw new BusinessRuleException("PRODUCT_UNAVAILABLE", "Product variant is not available for purchase");
		}
		return variant;
	}

	private void assertStockAvailable(UUID variantId, int requestedQty) {
		int available = inventoryRepository.findByVariantId(variantId)
				.map(ProductInventory::getAvailableQuantity)
				.orElse(0);
		if (requestedQty > available) {
			throw new BusinessRuleException(
					"INSUFFICIENT_STOCK",
					"Requested quantity (" + requestedQty + ") exceeds available stock (" + available + ")"
			);
		}
	}

	private CartResponse buildCartResponse(Cart cart) {
		List<CartItem> items = cartItemRepository.findDetailedByCartId(cart.getId());
		List<UUID> variantIds = items.stream().map(i -> i.getVariant().getId()).toList();
		Map<UUID, Integer> stockMap = variantIds.isEmpty()
				? Map.of()
				: inventoryRepository.findByVariantIdIn(variantIds).stream()
						.collect(Collectors.toMap(pi -> pi.getVariant().getId(), ProductInventory::getAvailableQuantity));

		boolean hasUnavailable = false;
		BigDecimal subtotal = BigDecimal.ZERO;
		List<CartItemResponse> responses = new java.util.ArrayList<>(items.size());

		for (CartItem item : items) {
			ProductVariant v = item.getVariant();
			int availableStock = stockMap.getOrDefault(v.getId(), 0);
			boolean available = true;
			String reason = null;

			if (!v.isActive() || v.getProduct().getStatus() != ProductStatus.ACTIVE) {
				available = false;
				reason = "Product is no longer active";
			} else if (item.getQuantity() > availableStock) {
				available = false;
				reason = "Only " + availableStock + " unit(s) available in stock";
			}

			BigDecimal unitPrice = v.getPrice().setScale(2, RoundingMode.HALF_UP);
			BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(item.getQuantity())).setScale(2, RoundingMode.HALF_UP);
			if (available) {
				subtotal = subtotal.add(lineTotal);
			} else {
				hasUnavailable = true;
			}

			responses.add(new CartItemResponse(
					item.getId(),
					v.getId(),
					v.getProduct().getId(),
					v.getProduct().getSellerProfile().getId(),
					v.getProduct().getSellerProfile().getStoreName(),
					v.getProduct().getTitle(),
					v.getTitle(),
					v.getSku(),
					item.getQuantity(),
					unitPrice,
					lineTotal,
					availableStock,
					available,
					reason
			));
		}

		return new CartResponse(
				cart.getId(),
				responses,
				subtotal.setScale(2, RoundingMode.HALF_UP),
				hasUnavailable
		);
	}
}
