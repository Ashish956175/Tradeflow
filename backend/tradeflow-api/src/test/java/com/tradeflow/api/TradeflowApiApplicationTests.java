package com.tradeflow.api;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest(properties = {
		"JWT_SECRET=VGhpcy1pcy1hLXRlc3Qtc2VjcmV0LWtleS1mb3ItdHJhZGVmbG93"
})
@Testcontainers
class TradeflowApiApplicationTests {

	@Container
	static final MySQLContainer<?> mysql =
			new MySQLContainer<>("mysql:8.0.36")
					.withDatabaseName("tradeflow_test")
					.withUsername("test")
					.withPassword("test");

	@DynamicPropertySource
	static void configureDatabase(DynamicPropertyRegistry registry) {
		registry.add("spring.datasource.url", mysql::getJdbcUrl);
		registry.add("spring.datasource.username", mysql::getUsername);
		registry.add("spring.datasource.password", mysql::getPassword);
		registry.add(
				"spring.datasource.driver-class-name",
				mysql::getDriverClassName
		);
	}

	@Test
	void contextLoads() {
	}

}
