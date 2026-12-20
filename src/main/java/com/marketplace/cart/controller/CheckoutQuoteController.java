package com.marketplace.cart.controller;

import com.marketplace.cart.dto.CheckoutQuoteRequest;
import com.marketplace.cart.dto.CheckoutQuoteResponse;
import com.marketplace.cart.service.CheckoutQuoteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Checkout", description = "Server-calculated checkout quotes")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/checkout")
public class CheckoutQuoteController {

	private final CheckoutQuoteService checkoutQuoteService;

	public CheckoutQuoteController(CheckoutQuoteService checkoutQuoteService) {
		this.checkoutQuoteService = checkoutQuoteService;
	}

	@Operation(summary = "Generate a server-calculated checkout quote grouped by seller (does not reserve stock)")
	@PostMapping("/quote")
	public ResponseEntity<CheckoutQuoteResponse> quote(@Valid @RequestBody CheckoutQuoteRequest request) {
		return ResponseEntity.ok(checkoutQuoteService.quote(request));
	}
}
