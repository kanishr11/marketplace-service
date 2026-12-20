package com.marketplace.user.controller;

import com.marketplace.user.dto.AddressRequest;
import com.marketplace.user.dto.AddressResponse;
import com.marketplace.user.service.AddressService;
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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Addresses", description = "Current user address book")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/customer/addresses")
public class AddressController {

	private final AddressService addressService;

	public AddressController(AddressService addressService) {
		this.addressService = addressService;
	}

	@Operation(summary = "List own addresses")
	@GetMapping
	public ResponseEntity<List<AddressResponse>> list() {
		return ResponseEntity.ok(addressService.listMine());
	}

	@Operation(summary = "Create an address")
	@PostMapping
	public ResponseEntity<AddressResponse> create(@Valid @RequestBody AddressRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(addressService.create(request));
	}

	@Operation(summary = "Update an own address")
	@PutMapping("/{id}")
	public ResponseEntity<AddressResponse> update(
			@PathVariable UUID id,
			@Valid @RequestBody AddressRequest request
	) {
		return ResponseEntity.ok(addressService.update(id, request));
	}

	@Operation(summary = "Delete an own address")
	@DeleteMapping("/{id}")
	public ResponseEntity<Void> delete(@PathVariable UUID id) {
		addressService.delete(id);
		return ResponseEntity.noContent().build();
	}

	@Operation(summary = "Set an own address as default")
	@PatchMapping("/{id}/default")
	public ResponseEntity<AddressResponse> setDefault(@PathVariable UUID id) {
		return ResponseEntity.ok(addressService.setDefault(id));
	}
}
