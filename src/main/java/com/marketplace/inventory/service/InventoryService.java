package com.marketplace.inventory.service;

import com.marketplace.catalogue.entity.ProductVariant;
import com.marketplace.catalogue.repository.ProductVariantRepository;
import com.marketplace.common.exception.BusinessRuleException;
import com.marketplace.common.exception.ResourceNotFoundException;
import com.marketplace.common.security.CurrentUser;
import com.marketplace.inventory.dto.InventoryMovementResponse;
import com.marketplace.inventory.dto.InventoryResponse;
import com.marketplace.inventory.dto.SetStockRequest;
import com.marketplace.inventory.entity.InventoryMovement;
import com.marketplace.inventory.entity.MovementType;
import com.marketplace.inventory.entity.ProductInventory;
import com.marketplace.inventory.entity.ReservationStatus;
import com.marketplace.inventory.entity.StockReservation;
import com.marketplace.inventory.repository.InventoryMovementRepository;
import com.marketplace.inventory.repository.ProductInventoryRepository;
import com.marketplace.inventory.repository.StockReservationRepository;
import com.marketplace.seller.entity.SellerProfile;
import com.marketplace.seller.entity.SellerStatus;
import com.marketplace.seller.repository.SellerProfileRepository;
import com.marketplace.user.entity.User;
import com.marketplace.user.repository.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryService {

	private final ProductInventoryRepository inventoryRepository;
	private final InventoryMovementRepository movementRepository;
	private final StockReservationRepository reservationRepository;
	private final ProductVariantRepository variantRepository;
	private final SellerProfileRepository sellerProfileRepository;
	private final UserRepository userRepository;
	private final CurrentUser currentUser;

	public InventoryService(
			ProductInventoryRepository inventoryRepository,
			InventoryMovementRepository movementRepository,
			StockReservationRepository reservationRepository,
			ProductVariantRepository variantRepository,
			SellerProfileRepository sellerProfileRepository,
			UserRepository userRepository,
			CurrentUser currentUser
	) {
		this.inventoryRepository = inventoryRepository;
		this.movementRepository = movementRepository;
		this.reservationRepository = reservationRepository;
		this.variantRepository = variantRepository;
		this.sellerProfileRepository = sellerProfileRepository;
		this.userRepository = userRepository;
		this.currentUser = currentUser;
	}

	@Transactional
	public InventoryResponse setStock(UUID variantId, SetStockRequest request) {
		SellerProfile seller = requireApprovedSeller();
		ProductVariant variant = requireOwnedVariant(variantId, seller.getId());
		User actor = userRepository.getReferenceById(currentUser.id());

		ProductInventory inventory = inventoryRepository.findByVariantId(variantId).orElse(null);
		MovementType movementType;
		int delta;

		if (inventory == null) {
			inventory = new ProductInventory();
			inventory.setVariant(variant);
			inventory.setQuantityOnHand(request.quantityOnHand());
			inventory.setQuantityReserved(0);
			inventory.setLowStockThreshold(request.lowStockThreshold() == null ? 5 : request.lowStockThreshold());
			movementType = MovementType.INITIAL;
			delta = request.quantityOnHand();
		} else {
			if (request.quantityOnHand() < inventory.getQuantityReserved()) {
				throw new BusinessRuleException(
						"STOCK_BELOW_RESERVED",
						"quantityOnHand cannot be less than currently reserved quantity (" + inventory.getQuantityReserved() + ")"
				);
			}
			delta = request.quantityOnHand() - inventory.getQuantityOnHand();
			inventory.setQuantityOnHand(request.quantityOnHand());
			if (request.lowStockThreshold() != null) {
				inventory.setLowStockThreshold(request.lowStockThreshold());
			}
			movementType = MovementType.ADJUSTMENT;
		}

		ProductInventory saved = inventoryRepository.save(inventory);
		recordMovement(variant, movementType, delta, request.reference(), actor);
		return toInventoryResponse(saved, variant);
	}

	@Transactional(readOnly = true)
	public Page<InventoryResponse> listOwnInventory(Pageable pageable) {
		SellerProfile seller = requireApprovedSeller();
		return inventoryRepository.findBySellerProfileId(seller.getId(), pageable)
				.map(pi -> toInventoryResponse(pi, pi.getVariant()));
	}

	@Transactional(readOnly = true)
	public List<InventoryMovementResponse> getMovements(UUID variantId) {
		SellerProfile seller = requireApprovedSeller();
		requireOwnedVariant(variantId, seller.getId());
		return movementRepository.findByVariantIdOrderByCreatedAtDesc(variantId).stream()
				.map(m -> new InventoryMovementResponse(
						m.getId(),
						m.getVariant().getId(),
						m.getType(),
						m.getQuantityChange(),
						m.getReference(),
						m.getCreatedBy() == null ? null : m.getCreatedBy().getId(),
						m.getCreatedAt()
				))
				.toList();
	}

	@Transactional(readOnly = true)
	public List<InventoryResponse> listLowStock() {
		SellerProfile seller = requireApprovedSeller();
		return inventoryRepository.findLowStockBySellerProfileId(seller.getId()).stream()
				.map(pi -> toInventoryResponse(pi, pi.getVariant()))
				.toList();
	}

	// --- Internal transactional operations for Phase 6 (Cart/Quote) & Phase 7 (Orders/Payment) ---

	@Transactional
	public UUID reserve(UUID variantId, int qty, String reference, Instant expiresAt) {
		if (qty <= 0) {
			throw new BusinessRuleException("INVALID_QUANTITY", "Reservation quantity must be positive");
		}
		if (reference == null || reference.isBlank()) {
			throw new BusinessRuleException("INVALID_REFERENCE", "Reservation reference is required");
		}
		if (expiresAt == null || !expiresAt.isAfter(Instant.now())) {
			throw new BusinessRuleException("INVALID_EXPIRY", "Reservation expiry must be in the future");
		}

		// Single atomic conditional UPDATE prevents overselling under concurrent requests.
		int updated = inventoryRepository.tryReserve(variantId, qty, Instant.now());
		if (updated == 0) {
			throw new BusinessRuleException("INSUFFICIENT_STOCK", "Insufficient available stock for variant");
		}

		ProductVariant variantRef = variantRepository.getReferenceById(variantId);
		StockReservation reservation = new StockReservation();
		reservation.setVariant(variantRef);
		reservation.setQuantity(qty);
		reservation.setStatus(ReservationStatus.ACTIVE);
		reservation.setExpiresAt(expiresAt);
		reservation.setReference(reference.trim());
		StockReservation saved = reservationRepository.save(reservation);

		recordMovement(variantRef, MovementType.RESERVE, -qty, reference.trim(), null);
		return saved.getId();
	}

	@Transactional
	public void release(UUID reservationId) {
		StockReservation reservation = reservationRepository.findByIdForUpdate(reservationId)
				.orElseThrow(() -> new ResourceNotFoundException("Stock reservation not found"));
		if (reservation.getStatus() != ReservationStatus.ACTIVE) {
			throw new BusinessRuleException("INVALID_RESERVATION_STATE", "Reservation is not active");
		}

		int updated = inventoryRepository.releaseReserved(
				reservation.getVariant().getId(),
				reservation.getQuantity(),
				Instant.now()
		);
		if (updated == 0) {
			throw new BusinessRuleException("INVENTORY_RELEASE_FAILED", "Could not release reserved stock");
		}

		reservation.setStatus(ReservationStatus.RELEASED);
		reservationRepository.save(reservation);
		recordMovement(reservation.getVariant(), MovementType.RELEASE, reservation.getQuantity(), reservation.getReference(), null);
	}

	@Transactional
	public void confirmSale(UUID reservationId) {
		StockReservation reservation = reservationRepository.findByIdForUpdate(reservationId)
				.orElseThrow(() -> new ResourceNotFoundException("Stock reservation not found"));
		if (reservation.getStatus() != ReservationStatus.ACTIVE) {
			throw new BusinessRuleException("INVALID_RESERVATION_STATE", "Reservation is not active");
		}

		int updated = inventoryRepository.confirmReservedSale(
				reservation.getVariant().getId(),
				reservation.getQuantity(),
				Instant.now()
		);
		if (updated == 0) {
			throw new BusinessRuleException("INVENTORY_SALE_FAILED", "Could not confirm sale for reserved stock");
		}

		reservation.setStatus(ReservationStatus.CONVERTED);
		reservationRepository.save(reservation);
		recordMovement(reservation.getVariant(), MovementType.SALE, -reservation.getQuantity(), reservation.getReference(), null);
	}

	@Transactional
	public void expireReservation(UUID reservationId) {
		StockReservation reservation = reservationRepository.findByIdForUpdate(reservationId)
				.orElseThrow(() -> new ResourceNotFoundException("Stock reservation not found"));
		if (reservation.getStatus() != ReservationStatus.ACTIVE) {
			return;
		}
		int updated = inventoryRepository.releaseReserved(
				reservation.getVariant().getId(),
				reservation.getQuantity(),
				Instant.now()
		);
		if (updated == 0) {
			throw new BusinessRuleException("INVENTORY_RELEASE_FAILED", "Could not release expired reservation stock");
		}
		reservation.setStatus(ReservationStatus.EXPIRED);
		reservationRepository.save(reservation);
		recordMovement(reservation.getVariant(), MovementType.RELEASE, reservation.getQuantity(),
				"expired:" + reservation.getReference(), null);
	}

	@Transactional(readOnly = true)
	public boolean hasExpiredReservation(List<UUID> reservationIds, Instant now) {
		if (reservationIds.isEmpty()) {
			return false;
		}
		return reservationRepository.findAllById(reservationIds).stream()
				.anyMatch(r -> r.getStatus() == ReservationStatus.ACTIVE && !r.getExpiresAt().isAfter(now));
	}

	@Transactional
	public void restockRejectedItem(UUID variantId, int qty, String reference, UUID actorUserId) {
		if (qty <= 0) {
			return;
		}
		inventoryRepository.restock(variantId, qty, Instant.now());
		ProductVariant variantRef = variantRepository.getReferenceById(variantId);
		User actorRef = actorUserId == null ? null : userRepository.getReferenceById(actorUserId);
		recordMovement(variantRef, MovementType.ADJUSTMENT, qty, reference, actorRef);
	}

	private void recordMovement(ProductVariant variant, MovementType type, int change, String reference, User actor) {
		InventoryMovement movement = new InventoryMovement();
		movement.setVariant(variant);
		movement.setType(type);
		movement.setQuantityChange(change);
		movement.setReference(reference);
		movement.setCreatedBy(actor);
		movementRepository.save(movement);
	}

	private InventoryResponse toInventoryResponse(ProductInventory pi, ProductVariant v) {
		int available = pi.getAvailableQuantity();
		return new InventoryResponse(
				v.getId(),
				v.getSku(),
				v.getTitle(),
				v.getProduct().getId(),
				v.getProduct().getTitle(),
				pi.getQuantityOnHand(),
				pi.getQuantityReserved(),
				available,
				pi.getLowStockThreshold(),
				available <= pi.getLowStockThreshold(),
				pi.getUpdatedAt()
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

	private ProductVariant requireOwnedVariant(UUID variantId, UUID sellerProfileId) {
		ProductVariant variant = variantRepository.findWithProductAndSellerById(variantId)
				.orElseThrow(() -> new ResourceNotFoundException("Product variant not found"));
		if (!variant.getProduct().getSellerProfile().getId().equals(sellerProfileId)) {
			throw new AccessDeniedException("You do not own this product variant");
		}
		return variant;
	}
}
