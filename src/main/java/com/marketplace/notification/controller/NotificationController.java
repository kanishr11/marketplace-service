package com.marketplace.notification.controller;

import com.marketplace.notification.dto.NotificationResponse;
import com.marketplace.notification.service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Notifications", description = "In-app notifications for the current user")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

	private final NotificationService notificationService;

	public NotificationController(NotificationService notificationService) {
		this.notificationService = notificationService;
	}

	@Operation(summary = "List own notifications (paginated)")
	@GetMapping
	public ResponseEntity<Page<NotificationResponse>> list(@PageableDefault(size = 20) Pageable pageable) {
		return ResponseEntity.ok(notificationService.listMine(pageable));
	}

	@Operation(summary = "Mark own notification as read")
	@PostMapping("/{id}/read")
	public ResponseEntity<NotificationResponse> markRead(@PathVariable UUID id) {
		return ResponseEntity.ok(notificationService.markRead(id));
	}
}
