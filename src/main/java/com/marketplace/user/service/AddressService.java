package com.marketplace.user.service;

import com.marketplace.common.exception.ResourceNotFoundException;
import com.marketplace.common.security.CurrentUser;
import com.marketplace.user.dto.AddressRequest;
import com.marketplace.user.dto.AddressResponse;
import com.marketplace.user.entity.User;
import com.marketplace.user.entity.UserAddress;
import com.marketplace.user.repository.UserAddressRepository;
import com.marketplace.user.repository.UserRepository;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AddressService {

	private final UserAddressRepository addressRepository;
	private final UserRepository userRepository;
	private final CurrentUser currentUser;

	public AddressService(
			UserAddressRepository addressRepository,
			UserRepository userRepository,
			CurrentUser currentUser
	) {
		this.addressRepository = addressRepository;
		this.userRepository = userRepository;
		this.currentUser = currentUser;
	}

	@Transactional(readOnly = true)
	public List<AddressResponse> listMine() {
		return addressRepository.findByUserIdOrderByDefaultAddressDescCreatedAtDesc(currentUser.id()).stream()
				.map(this::toResponse)
				.toList();
	}

	@Transactional
	public AddressResponse create(AddressRequest request) {
		UUID userId = currentUser.id();
		User user = userRepository.getReferenceById(userId);
		boolean makeDefault = Boolean.TRUE.equals(request.isDefault());
		if (makeDefault) {
			addressRepository.clearDefaultForUser(userId);
		}
		UserAddress address = new UserAddress();
		address.setUser(user);
		apply(address, request);
		address.setDefaultAddress(makeDefault);
		return toResponse(addressRepository.save(address));
	}

	@Transactional
	public AddressResponse update(UUID id, AddressRequest request) {
		UUID userId = currentUser.id();
		UserAddress address = requireOwned(id, userId);
		if (Boolean.TRUE.equals(request.isDefault())) {
			addressRepository.clearDefaultForUser(userId);
			address.setDefaultAddress(true);
		} else if (Boolean.FALSE.equals(request.isDefault())) {
			address.setDefaultAddress(false);
		}
		apply(address, request);
		return toResponse(addressRepository.save(address));
	}

	@Transactional
	public void delete(UUID id) {
		UserAddress address = requireOwned(id, currentUser.id());
		addressRepository.delete(address);
	}

	@Transactional
	public AddressResponse setDefault(UUID id) {
		UUID userId = currentUser.id();
		UserAddress address = requireOwned(id, userId);
		addressRepository.clearDefaultForUser(userId);
		address.setDefaultAddress(true);
		return toResponse(addressRepository.save(address));
	}

	@Transactional(readOnly = true)
	public UserAddress requireOwned(UUID id, UUID userId) {
		return addressRepository.findByIdAndUserId(id, userId)
				.orElseThrow(() -> new ResourceNotFoundException("Address not found"));
	}

	private void apply(UserAddress address, AddressRequest request) {
		address.setFullName(request.fullName().trim());
		address.setPhone(request.phone().trim());
		address.setLine1(request.line1().trim());
		address.setLine2(request.line2() == null || request.line2().isBlank() ? null : request.line2().trim());
		address.setCity(request.city().trim());
		address.setState(request.state().trim());
		address.setPostalCode(request.postalCode().trim());
		String country = (request.country() == null || request.country().isBlank())
				? "IN"
				: request.country().trim().toUpperCase(Locale.ROOT);
		address.setCountry(country);
	}

	private AddressResponse toResponse(UserAddress a) {
		return new AddressResponse(
				a.getId(), a.getFullName(), a.getPhone(), a.getLine1(), a.getLine2(),
				a.getCity(), a.getState(), a.getPostalCode(), a.getCountry(),
				a.isDefaultAddress(), a.getCreatedAt(), a.getUpdatedAt()
		);
	}
}
