package com.marketplace;

import com.marketplace.common.config.DevDatabaseInitializer;
import com.marketplace.common.security.JwtProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(JwtProperties.class)
public class MarketplaceApplication {

	public static void main(String[] args) {
		SpringApplication app = new SpringApplication(MarketplaceApplication.class);
		app.addInitializers(new DevDatabaseInitializer());
		app.run(args);
	}

}
