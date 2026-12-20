package com.marketplace.notification.service;

import com.marketplace.common.exception.ResourceNotFoundException;
import com.marketplace.common.security.CurrentUser;
import com.marketplace.notification.dto.NotificationResponse;
import com.marketplace.notification.entity.Notification;
import com.marketplace.notification.repository.NotificationRepository;
import com.marketplace.user.repository.UserRepository;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {

	private final NotificationRepository notificationRepository;
	private final UserRepository userRepository;
	private final CurrentUser currentUser;

	public NotificationService(
			NotificationRepository notificationRepository,
			UserRepository userRepository,
			CurrentUser currentUser
	) {
		this.notificationRepository = notificationRepository;
		this.userRepository = userRepository;
		this.currentUser = currentUser;
	}

	@Transactional
	public void notify(UUID userId, String title, String body, String type) {
		Notification n = new Notification();
		n.setUser(userRepository.getReferenceById(userId));
		n.setTitle(title);
		n.setBody(body);
		n.setType(type);
		n.setRead(false);
		notificationRepository.save(n);
	}

	@Transactional(readOnly = true)
	public Page<NotificationResponse> listMine(Pageable pageable) {
		return notificationRepository.findByUserIdOrderByCreatedAtDesc(currentUser.id(), pageable)
				.map(this::toResponse);
	}

	@Transactional
	public NotificationResponse markRead(UUID id) {
		Notification n = notificationRepository.findByIdAndUserId(id, currentUser.id())
				.orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
		n.setRead(true);
		return toResponse(notificationRepository.save(n));
	}

	private NotificationResponse toResponse(Notification n) {
		return new NotificationResponse(n.getId(), n.getTitle(), n.getBody(), n.getType(), n.isRead(), n.getCreatedAt());
	}
}
