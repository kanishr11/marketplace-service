package com.marketplace.auth.mapper;

import com.marketplace.auth.dto.MeResponse;
import com.marketplace.auth.dto.UserSummaryResponse;
import com.marketplace.user.entity.Role;
import com.marketplace.user.entity.RoleName;
import com.marketplace.user.entity.User;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface AuthMapper {

	@Mapping(target = "roles", expression = "java(mapRoleNames(user.getRoles()))")
	UserSummaryResponse toUserSummary(User user);

	@Mapping(target = "roles", expression = "java(mapRoleNames(user.getRoles()))")
	@Mapping(target = "canSwitchToSeller", expression = "java(hasSellerRole(user.getRoles()))")
	MeResponse toMeResponse(User user);

	default Set<String> mapRoleNames(Set<Role> roles) {
		if (roles == null || roles.isEmpty()) {
			return Set.of();
		}
		return roles.stream()
				.map(role -> role.getName().name())
				.collect(Collectors.toCollection(TreeSet::new));
	}

	default boolean hasSellerRole(Set<Role> roles) {
		return roles != null && roles.stream().anyMatch(role -> role.getName() == RoleName.SELLER);
	}
}
