package com.marketplace.seller.service;

import com.marketplace.auth.service.RefreshTokenService;
import com.marketplace.common.audit.AuditLogService;
import com.marketplace.common.exception.BusinessRuleException;
import com.marketplace.common.exception.ConflictException;
import com.marketplace.common.exception.ResourceNotFoundException;
import com.marketplace.common.security.CurrentUser;
import com.marketplace.seller.dto.SellerApplicationResponse;
import com.marketplace.seller.dto.SellerApplyRequest;
import com.marketplace.seller.dto.SellerDocumentRequest;
import com.marketplace.seller.dto.SellerDocumentResponse;
import com.marketplace.seller.entity.SellerDocument;
import com.marketplace.seller.entity.SellerProfile;
import com.marketplace.seller.entity.SellerStatus;
import com.marketplace.seller.entity.SellerStatusHistory;
import com.marketplace.seller.mapper.SellerMapper;
import com.marketplace.seller.repository.SellerDocumentRepository;
import com.marketplace.seller.repository.SellerProfileRepository;
import com.marketplace.seller.repository.SellerStatusHistoryRepository;
import com.marketplace.user.entity.Role;
import com.marketplace.user.entity.RoleName;
import com.marketplace.user.entity.User;
import com.marketplace.user.repository.RoleRepository;
import com.marketplace.user.repository.UserRepository;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SellerOnboardingService {

	private final SellerProfileRepository profileRepository;
	private final SellerDocumentRepository documentRepository;
	private final SellerStatusHistoryRepository historyRepository;
	private final UserRepository userRepository;
	private final RoleRepository roleRepository;
	private final SellerMapper sellerMapper;
	private final CurrentUser currentUser;
	private final RefreshTokenService refreshTokenService;
	private final AuditLogService auditLogService;

	public SellerOnboardingService(
			SellerProfileRepository profileRepository,
			SellerDocumentRepository documentRepository,
			SellerStatusHistoryRepository historyRepository,
			UserRepository userRepository,
			RoleRepository roleRepository,
			SellerMapper sellerMapper,
			CurrentUser currentUser,
			RefreshTokenService refreshTokenService,
			AuditLogService auditLogService
	) {
		this.profileRepository = profileRepository;
		this.documentRepository = documentRepository;
		this.historyRepository = historyRepository;
		this.userRepository = userRepository;
		this.roleRepository = roleRepository;
		this.sellerMapper = sellerMapper;
		this.currentUser = currentUser;
		this.refreshTokenService = refreshTokenService;
		this.auditLogService = auditLogService;
	}

	@Transactional
	public SellerApplicationResponse apply(SellerApplyRequest request) {
		UUID userId = currentUser.id();
		if (profileRepository.existsByUserId(userId)) {
			throw new ConflictException("SELLER_APPLICATION_EXISTS", "A seller application already exists for this user");
		}
		User user = userRepository.findById(userId)
				.orElseThrow(() -> new ResourceNotFoundException("User not found"));

		SellerProfile profile = new SellerProfile();
		profile.setUser(user);
		profile.setStoreName(request.storeName().trim());
		profile.setStoreSlug(generateUniqueSlug(request.storeName()));
		profile.setBusinessName(request.businessName().trim());
		profile.setGstNumber(blankToNull(request.gstNumber()));
		profile.setPanNumber(blankToNull(request.panNumber()));
		profile.setDescription(blankToNull(request.description()));
		profile.setSupportEmail(blankToNull(request.supportEmail()));
		profile.setSupportPhone(blankToNull(request.supportPhone()));
		profile.setStatus(SellerStatus.PENDING);

		SellerProfile saved = profileRepository.save(profile);
		recordHistory(saved, null, SellerStatus.PENDING, "Application submitted", user);
		auditLogService.record(userId, "SELLER_APPLICATION_SUBMITTED", "seller_profile:" + saved.getId(),
				Map.of("storeSlug", saved.getStoreSlug(), "status", SellerStatus.PENDING.name()));
		return toResponse(saved);
	}

	@Transactional
	public SellerDocumentResponse addDocument(SellerDocumentRequest request) {
		UUID userId = currentUser.id();
		SellerProfile profile = profileRepository.findByUserId(userId)
				.orElseThrow(() -> new ResourceNotFoundException("Seller application not found"));

		SellerDocument doc = new SellerDocument();
		doc.setSellerProfile(profile);
		doc.setDocumentType(request.documentType().trim().toUpperCase(Locale.ROOT));
		doc.setDocumentNumber(blankToNull(request.documentNumber()));
		doc.setFileUrl(request.fileUrl().trim());
		doc.setFileName(request.fileName().trim());
		doc.setContentType(blankToNull(request.contentType()));
		SellerDocument saved = documentRepository.save(doc);

		auditLogService.record(userId, "SELLER_DOCUMENT_ADDED", "seller_document:" + saved.getId(),
				Map.of("sellerProfileId", profile.getId().toString(), "documentType", saved.getDocumentType()));
		return sellerMapper.toDocumentResponse(saved);
	}

	@Transactional(readOnly = true)
	public SellerApplicationResponse getMyStatus() {
		SellerProfile profile = profileRepository.findByUserId(currentUser.id())
				.orElseThrow(() -> new ResourceNotFoundException("Seller application not found"));
		return toResponse(profile);
	}

	@Transactional(readOnly = true)
	public List<SellerApplicationResponse> listApplications(SellerStatus status) {
		List<SellerProfile> profiles = status == null
				? profileRepository.findAllByOrderByCreatedAtDesc()
				: profileRepository.findByStatusOrderByCreatedAtDesc(status);
		return profiles.stream().map(this::toResponse).toList();
	}

	@Transactional(readOnly = true)
	public SellerApplicationResponse getApplication(UUID applicationId) {
		return toResponse(findProfile(applicationId));
	}

	@Transactional
	public SellerApplicationResponse approve(UUID applicationId) {
		SellerProfile profile = findProfile(applicationId);
		if (profile.getStatus() == SellerStatus.APPROVED) {
			throw new BusinessRuleException("INVALID_STATUS_TRANSITION", "Seller application is already approved");
		}
		SellerStatus previous = profile.getStatus();
		profile.setStatus(SellerStatus.APPROVED);
		profile.setRejectionReason(null);
		profile.setApprovedAt(Instant.now());
		profile.setSuspendedAt(null);
		profileRepository.save(profile);

		User applicant = userRepository.findWithRolesById(profile.getUser().getId())
				.orElseThrow(() -> new ResourceNotFoundException("Applicant user not found"));
		Role sellerRole = roleRepository.findByName(RoleName.SELLER)
				.orElseThrow(() -> new IllegalStateException("SELLER role is not seeded"));
		if (applicant.getRoles().add(sellerRole)) {
			applicant.incrementTokenVersion();
			userRepository.save(applicant);
			refreshTokenService.revokeAllForUser(applicant.getId());
		}

		User admin = currentAdmin();
		recordHistory(profile, previous, SellerStatus.APPROVED, null, admin);
		auditLogService.record(admin.getId(), "SELLER_APPROVED", "seller_profile:" + profile.getId(),
				Map.of("fromStatus", previous.name(), "toStatus", SellerStatus.APPROVED.name(),
						"applicantUserId", applicant.getId().toString()));
		return toResponse(profile);
	}

	@Transactional
	public SellerApplicationResponse reject(UUID applicationId, String reason) {
		SellerProfile profile = findProfile(applicationId);
		if (profile.getStatus() == SellerStatus.REJECTED) {
			throw new BusinessRuleException("INVALID_STATUS_TRANSITION", "Seller application is already rejected");
		}
		SellerStatus previous = profile.getStatus();
		String trimmedReason = reason.trim();
		profile.setStatus(SellerStatus.REJECTED);
		profile.setRejectionReason(trimmedReason);
		profileRepository.save(profile);

		revokeSellerRoleAndSessions(profile.getUser().getId());
		User admin = currentAdmin();
		recordHistory(profile, previous, SellerStatus.REJECTED, trimmedReason, admin);
		auditLogService.record(admin.getId(), "SELLER_REJECTED", "seller_profile:" + profile.getId(),
				Map.of("fromStatus", previous.name(), "toStatus", SellerStatus.REJECTED.name(),
						"reason", trimmedReason));
		return toResponse(profile);
	}

	@Transactional
	public SellerApplicationResponse suspend(UUID applicationId, String reason) {
		SellerProfile profile = findProfile(applicationId);
		if (profile.getStatus() == SellerStatus.SUSPENDED) {
			throw new BusinessRuleException("INVALID_STATUS_TRANSITION", "Seller is already suspended");
		}
		SellerStatus previous = profile.getStatus();
		String cleanReason = blankToNull(reason);
		profile.setStatus(SellerStatus.SUSPENDED);
		profile.setSuspendedAt(Instant.now());
		profileRepository.save(profile);

		revokeSellerRoleAndSessions(profile.getUser().getId());
		User admin = currentAdmin();
		recordHistory(profile, previous, SellerStatus.SUSPENDED, cleanReason, admin);

		Map<String, Object> metadata = new LinkedHashMap<>();
		metadata.put("fromStatus", previous.name());
		metadata.put("toStatus", SellerStatus.SUSPENDED.name());
		if (cleanReason != null) {
			metadata.put("reason", cleanReason);
		}
		auditLogService.record(admin.getId(), "SELLER_SUSPENDED", "seller_profile:" + profile.getId(), metadata);
		return toResponse(profile);
	}

	private SellerProfile findProfile(UUID applicationId) {
		return profileRepository.findById(applicationId)
				.orElseThrow(() -> new ResourceNotFoundException("Seller application not found"));
	}

	private User currentAdmin() {
		return userRepository.findById(currentUser.id())
				.orElseThrow(() -> new ResourceNotFoundException("Admin user not found"));
	}

	private void revokeSellerRoleAndSessions(UUID userId) {
		userRepository.findWithRolesById(userId).ifPresent(user -> {
			boolean removed = user.getRoles().removeIf(role -> role.getName() == RoleName.SELLER);
			if (removed) {
				user.incrementTokenVersion();
				userRepository.save(user);
			}
			refreshTokenService.revokeAllForUser(userId);
		});
	}

	private void recordHistory(SellerProfile profile, SellerStatus from, SellerStatus to, String reason, User changedBy) {
		SellerStatusHistory history = new SellerStatusHistory();
		history.setSellerProfile(profile);
		history.setFromStatus(from);
		history.setToStatus(to);
		history.setReason(reason);
		history.setChangedBy(changedBy);
		historyRepository.save(history);
	}

	private SellerApplicationResponse toResponse(SellerProfile profile) {
		List<SellerDocument> docs = documentRepository.findBySellerProfileIdOrderByCreatedAtDesc(profile.getId());
		List<SellerStatusHistory> history = historyRepository.findBySellerProfileIdOrderByCreatedAtDesc(profile.getId());
		return sellerMapper.toApplicationResponse(profile, docs, history);
	}

	private String generateUniqueSlug(String storeName) {
		String base = storeName.trim().toLowerCase(Locale.ROOT)
				.replaceAll("[^a-z0-9]+", "-")
				.replaceAll("^-|-$", "");
		if (base.isEmpty()) {
			base = "store";
		}
		if (base.length() > 140) {
			base = base.substring(0, 140);
		}
		String slug = base;
		int suffix = 1;
		while (profileRepository.existsByStoreSlug(slug)) {
			slug = base + "-" + suffix++;
		}
		return slug;
	}

	private static String blankToNull(String value) {
		if (value == null) {
			return null;
		}
		String trimmed = value.trim();
		return trimmed.isEmpty() ? null : trimmed;
	}
}
