package com.example.identity_service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest
class IdentityServiceApplicationTests {

	private static final KeyPair TEST_JWT_KEY_PAIR = generateJwtKeyPair();
	private static final Path TEST_PRIVATE_KEY = writeTestKey("private", TEST_JWT_KEY_PAIR.getPrivate().getEncoded(), "PRIVATE KEY");
	private static final Path TEST_PUBLIC_KEY = writeTestKey("public", TEST_JWT_KEY_PAIR.getPublic().getEncoded(), "PUBLIC KEY");

	@DynamicPropertySource
	static void jwtProperties(DynamicPropertyRegistry registry) {
		registry.add("auth.jwt.private-key-location", () -> TEST_PRIVATE_KEY.toUri().toString());
		registry.add("auth.jwt.public-key-location", () -> TEST_PUBLIC_KEY.toUri().toString());
	}

	@Test
	void contextLoads() {
	}

	private static KeyPair generateJwtKeyPair() {
		try {
			KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
			generator.initialize(2048, new SecureRandom());
			return generator.generateKeyPair();
		} catch (GeneralSecurityException exception) {
			throw new ExceptionInInitializerError(exception);
		}
	}

	private static Path writeTestKey(String name, byte[] encodedKey, String keyType) {
		try {
			Path keyFile = Files.createTempFile("identity-test-" + name + "-", ".pem");
			String pem = "-----BEGIN " + keyType + "-----\n"
				+ Base64.getMimeEncoder(64, new byte[] {'\n'}).encodeToString(encodedKey)
				+ "\n-----END " + keyType + "-----\n";
			Files.writeString(keyFile, pem);
			keyFile.toFile().deleteOnExit();
			return keyFile;
		} catch (IOException exception) {
			throw new ExceptionInInitializerError(exception);
		}
	}

}
