package com.marketplace.cart.service;

import com.marketplace.cart.dto.CartItemResponse;
import com.marketplace.cart.dto.CartResponse;
import com.marketplace.cart.dto.CheckoutQuoteRequest;
import com.marketplace.cart.dto.CheckoutQuoteResponse;
import com.marketplace.cart.dto.SellerQuoteGroupResponse;
import com.marketplace.common.exception.BusinessRuleException;
import com.marketplace.common.security.CurrentUser;
import com.marketplace.user.entity.UserAddress;
import com.marketplace.user.service.AddressService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CheckoutQuoteService {

	private final CartService cartService;
	private final AddressService addressService;
	private final CurrentUser currentUser;
	private final BigDecimal deliveryCharge;

	public CheckoutQuoteService(
			CartService cartService,
			AddressService addressService,
			CurrentUser currentUser,
			@Value("${app.checkout.delivery-charge:50.00}") BigDecimal deliveryCharge
	) {
		this.cartService = cartService;
		this.addressService = addressService;
		this.currentUser = currentUser;
		this.deliveryCharge = deliveryCharge.setScale(2, RoundingMode.HALF_UP);
	}

	@Transactional(readOnly = true)
	public CheckoutQuoteResponse quote(CheckoutQuoteRequest request) {
		UserAddress address = addressService.requireOwned(request.addressId(), currentUser.id());
		CartResponse cart = cartService.getMyCart();

		if (cart.items().isEmpty()) {
			throw new BusinessRuleException("EMPTY_CART", "Cart is empty");
		}
		if (cart.hasUnavailableItems()) {
			throw new BusinessRuleException(
					"CART_HAS_UNAVAILABLE_ITEMS",
					"Remove or update unavailable items before generating a checkout quote"
			);
		}

		// Group items by seller; all monetary totals are calculated server-side from DB prices.
		Map<UUID, List<CartItemResponse>> grouped = new LinkedHashMap<>();
		for (CartItemResponse item : cart.items()) {
			grouped.computeIfAbsent(item.sellerProfileId(), k -> new ArrayList<>()).add(item);
		}

		List<SellerQuoteGroupResponse> sellerGroups = new ArrayList<>();
		BigDecimal subtotal = BigDecimal.ZERO;
		for (Map.Entry<UUID, List<CartItemResponse>> entry : grouped.entrySet()) {
			List<CartItemResponse> items = entry.getValue();
			BigDecimal sellerSubtotal = items.stream()
					.map(CartItemResponse::lineTotal)
					.reduce(BigDecimal.ZERO, BigDecimal::add)
					.setScale(2, RoundingMode.HALF_UP);
			subtotal = subtotal.add(sellerSubtotal);
			sellerGroups.add(new SellerQuoteGroupResponse(
					entry.getKey(),
					items.get(0).sellerStoreName(),
					items,
					sellerSubtotal
			));
		}

		BigDecimal scaledSubtotal = subtotal.setScale(2, RoundingMode.HALF_UP);
		BigDecimal finalPayable = scaledSubtotal.add(deliveryCharge).setScale(2, RoundingMode.HALF_UP);

		return new CheckoutQuoteResponse(
				address.getId(),
				sellerGroups,
				scaledSubtotal,
				deliveryCharge,
				finalPayable,
				"INR"
		);
	}
}
