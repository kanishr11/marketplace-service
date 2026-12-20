package com.marketplace.cart.controller;

import com.marketplace.cart.dto.AddCartItemRequest;
import com.marketplace.cart.dto.CartResponse;
import com.marketplace.cart.dto.UpdateCartItemRequest;
import com.marketplace.cart.service.CartService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Cart", description = "Current user shopping cart")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/cart")
public class CartController {

	private final CartService cartService;

	public CartController(CartService cartService) {
		this.cartService = cartService;
	}

	@Operation(summary = "Get own cart with refreshed DB prices and stock availability")
	@GetMapping
	public ResponseEntity<CartResponse> getCart() {
		return ResponseEntity.ok(cartService.getMyCart());
	}

	@Operation(summary = "Add a variant to own cart")
	@PostMapping("/items")
	public ResponseEntity<CartResponse> addItem(@Valid @RequestBody AddCartItemRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(cartService.addItem(request));
	}

	@Operation(summary = "Update quantity of an item in own cart")
	@PatchMapping("/items/{id}")
	public ResponseEntity<CartResponse> updateItem(
			@PathVariable UUID id,
			@Valid @RequestBody UpdateCartItemRequest request
	) {
		return ResponseEntity.ok(cartService.updateItemQuantity(id, request));
	}

	@Operation(summary = "Remove an item from own cart")
	@DeleteMapping("/items/{id}")
	public ResponseEntity<CartResponse> removeItem(@PathVariable UUID id) {
		return ResponseEntity.ok(cartService.removeItem(id));
	}
}
