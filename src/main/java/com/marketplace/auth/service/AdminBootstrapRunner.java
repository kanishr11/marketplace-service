package com.marketplace.auth.service;

import com.marketplace.user.entity.Role;
import com.marketplace.user.entity.RoleName;
import com.marketplace.user.entity.User;
import com.marketplace.user.entity.UserStatus;
import com.marketplace.user.repository.RoleRepository;
import com.marketplace.user.repository.UserRepository;
import java.util.Locale;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
public class AdminBootstrapRunner implements CommandLineRunner {

	private static final int MIN_PASSWORD_LENGTH = 12;
	private static final Pattern STRONG_PASSWORD =
			Pattern.compile("^(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{12,}$");

	private final Environment environment;
	private final UserRepository userRepository;
	private final RoleRepository roleRepository;
	private final PasswordEncoder passwordEncoder;

	public AdminBootstrapRunner(
			Environment environment,
			UserRepository userRepository,
			RoleRepository roleRepository,
			PasswordEncoder passwordEncoder
	) {
		this.environment = environment;
		this.userRepository = userRepository;
		this.roleRepository = roleRepository;
		this.passwordEncoder = passwordEncoder;
	}

	@Override
	@Transactional
	public void run(String... args) {
		String email = environment.getProperty("ADMIN_EMAIL");
		String password = environment.getProperty("ADMIN_PASSWORD");
		if (email == null || email.isBlank() || password == null || password.isBlank()) {
			return;
		}
		validateAdminPassword(password);
		if (userRepository.existsByRoleName(RoleName.ADMIN)) {
			return;
		}

		String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
		if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
			log.warn("Skipping admin bootstrap because email={} already exists", normalizedEmail);
			return;
		}

		Role adminRole = roleRepository.findByName(RoleName.ADMIN)
				.orElseThrow(() -> new IllegalStateException("ADMIN role is not seeded"));

		User admin = new User();
		admin.setEmail(normalizedEmail);
		admin.setFullName("System Admin");
		admin.setPasswordHash(passwordEncoder.encode(password));
		admin.setStatus(UserStatus.ACTIVE);
		admin.setEmailVerified(true);
		admin.getRoles().add(adminRole);

		userRepository.save(admin);
		log.info("Bootstrapped initial ADMIN user with email={}", normalizedEmail);
	}

	public static void validateAdminPassword(String password) {
		if (password == null || password.length() < MIN_PASSWORD_LENGTH || !STRONG_PASSWORD.matcher(password).matches()) {
			throw new IllegalStateException(
					"ADMIN_PASSWORD must be at least 12 characters long and contain at least one uppercase letter, one digit, and one special character"
			);
		}
	}
}
