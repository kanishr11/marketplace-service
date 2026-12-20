package com.marketplace.common.audit;

import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Records security-relevant seller and admin actions.
 * Callers must NEVER pass passwords, tokens, JWTs, or full request bodies in metadata.
 */
@Service
public class AuditLogService {

	private final AuditLogRepository auditLogRepository;

	public AuditLogService(AuditLogRepository auditLogRepository) {
		this.auditLogRepository = auditLogRepository;
	}

	@Transactional
	public void record(UUID actorId, String action, String target, Map<String, Object> metadata) {
		AuditLog entry = new AuditLog();
		entry.setActorId(actorId);
		entry.setAction(action);
		entry.setTarget(target);
		entry.setMetadata(metadata);
		auditLogRepository.save(entry);
	}
}
