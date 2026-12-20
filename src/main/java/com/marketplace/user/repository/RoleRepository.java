package com.marketplace.user.repository;

import com.marketplace.user.entity.Role;
import com.marketplace.user.entity.RoleName;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoleRepository extends JpaRepository<Role, Short> {

	Optional<Role> findByName(RoleName name);
}
