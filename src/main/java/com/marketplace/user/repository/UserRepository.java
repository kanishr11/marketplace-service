package com.marketplace.user.repository;

import com.marketplace.user.entity.RoleName;
import com.marketplace.user.entity.User;
import com.marketplace.user.entity.UserStatus;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, UUID> {

	@EntityGraph(value = "User.withRoles")
	Optional<User> findByEmailIgnoreCase(String email);

	@EntityGraph(value = "User.withRoles")
	Optional<User> findWithRolesById(UUID id);

	boolean existsByEmailIgnoreCase(String email);

	boolean existsByPhone(String phone);

	@Query("SELECT u.status AS status, u.tokenVersion AS tokenVersion FROM User u WHERE u.id = :id")
	Optional<UserAuthState> findAuthStateById(@Param("id") UUID id);

	@Query("SELECT COUNT(u) > 0 FROM User u JOIN u.roles r WHERE r.name = :roleName")
	boolean existsByRoleName(@Param("roleName") RoleName roleName);

	interface UserAuthState {
		UserStatus getStatus();
		int getTokenVersion();
	}
}
