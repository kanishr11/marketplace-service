package com.marketplace.common.config;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.Profiles;

/**
 * Dev-only initializer that creates the configured PostgreSQL database if it does not exist yet,
 * before HikariCP, Flyway, and Hibernate attempt to connect.
 */
@Slf4j
public class DevDatabaseInitializer implements ApplicationContextInitializer<ConfigurableApplicationContext> {

	private static final Pattern PG_URL_PATTERN =
			Pattern.compile("^(jdbc:postgresql://[^/]+)/([A-Za-z_][A-Za-z0-9_]*)(\\?.*)?$");

	@Override
	public void initialize(ConfigurableApplicationContext context) {
		ConfigurableEnvironment env = context.getEnvironment();
		if (!env.acceptsProfiles(Profiles.of("dev"))) {
			return;
		}

		String url = env.getProperty("spring.datasource.url");
		String username = env.getProperty("spring.datasource.username");
		String password = env.getProperty("spring.datasource.password");
		if (url == null || username == null) {
			return;
		}

		Matcher matcher = PG_URL_PATTERN.matcher(url);
		if (!matcher.matches()) {
			return;
		}

		String serverPrefix = matcher.group(1);
		String dbName = matcher.group(2);
		String queryParams = matcher.group(3) == null ? "" : matcher.group(3);
		if ("postgres".equalsIgnoreCase(dbName)) {
			return;
		}

		String adminUrl = serverPrefix + "/postgres" + queryParams;
		try (Connection conn = DriverManager.getConnection(adminUrl, username, password)) {
			conn.setAutoCommit(true);
			boolean exists;
			try (PreparedStatement ps = conn.prepareStatement("SELECT 1 FROM pg_database WHERE datname = ?")) {
				ps.setString(1, dbName);
				try (ResultSet rs = ps.executeQuery()) {
					exists = rs.next();
				}
			}
			if (!exists) {
				try (Statement stmt = conn.createStatement()) {
					stmt.executeUpdate("CREATE DATABASE \"" + dbName + "\"");
				}
				log.info("Created PostgreSQL database '{}'", dbName);
			}
		} catch (Exception ex) {
			log.warn("Could not auto-create database '{}': {}", dbName, ex.getMessage());
		}
	}
}
