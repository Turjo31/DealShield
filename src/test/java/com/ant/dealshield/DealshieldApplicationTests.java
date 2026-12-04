package com.ant.dealshield;

import java.security.SecureRandom;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest
@ActiveProfiles("test")
class DealshieldApplicationTests {

	private static final String TEST_JWT_SECRET = generateJwtSecret();

	@DynamicPropertySource
	static void configureJwtKey(DynamicPropertyRegistry registry) {
		registry.add("dealshield.jwt.secret-base64", () -> TEST_JWT_SECRET);
	}

	@Test
	void contextLoads() {
	}

	private static String generateJwtSecret() {
		byte[] key = new byte[32];
		new SecureRandom().nextBytes(key);
		return Base64.getEncoder().encodeToString(key);
	}

}
