package com.marketplace.common.security;

import com.marketplace.common.exception.UnauthorizedException;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class CurrentUser {

	public AuthUser get() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || !(authentication.getPrincipal() instanceof AuthUser authUser)) {
			throw new UnauthorizedException("UNAUTHORIZED", "Authentication required");
		}
		return authUser;
	}

	public UUID id() {
		return get().id();
	}
}
