package com.marketplace.cart.controller;

import com.marketplace.cart.dto.WishlistItemRequest;
import com.marketplace.cart.dto.WishlistItemResponse;
import com.marketplace.cart.service.WishlistService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Wishlist", description = "Current user wishlist")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/customer/wishlist")
public class WishlistController {

	private final WishlistService wishlistService;

	public WishlistController(WishlistService wishlistService) {
		this.wishlistService = wishlistService;
	}

	@Operation(summary = "Get own wishlist items")
	@GetMapping
	public ResponseEntity<List<WishlistItemResponse>> list() {
		return ResponseEntity.ok(wishlistService.listMine());
	}

	@Operation(summary = "Add a product variant to own wishlist")
	@PostMapping("/items")
	public ResponseEntity<WishlistItemResponse> addItem(@Valid @RequestBody WishlistItemRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(wishlistService.addItem(request));
	}

	@Operation(summary = "Remove an item from own wishlist")
	@DeleteMapping("/items/{id}")
	public ResponseEntity<Void> removeItem(@PathVariable UUID id) {
		wishlistService.removeItem(id);
		return ResponseEntity.noContent().build();
	}
}
