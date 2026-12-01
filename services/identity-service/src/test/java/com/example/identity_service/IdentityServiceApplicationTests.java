package com.example.identity_service;

import com.example.identity_service.modules.auth.entity.User;
import com.example.identity_service.modules.auth.enums.RoleEnum;
import com.example.identity_service.modules.auth.repository.UserRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class IdentityServiceApplicationTests {

	private static final String WALLET_API_KEY = "test-wallet-identity-api-key";
	private static final KeyPair TEST_JWT_KEY_PAIR = generateJwtKeyPair();
	private static final Path TEST_PRIVATE_KEY = writeTestKey("private", TEST_JWT_KEY_PAIR.getPrivate().getEncoded(), "PRIVATE KEY");
	private static final Path TEST_PUBLIC_KEY = writeTestKey("public", TEST_JWT_KEY_PAIR.getPublic().getEncoded(), "PUBLIC KEY");

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserRepository userRepository;

	@DynamicPropertySource
	static void jwtProperties(DynamicPropertyRegistry registry) {
		registry.add("auth.jwt.private-key-location", () -> TEST_PRIVATE_KEY.toUri().toString());
		registry.add("auth.jwt.public-key-location", () -> TEST_PUBLIC_KEY.toUri().toString());
		registry.add("internal.security.api-key", () -> WALLET_API_KEY);
	}

	@Test
	void contextLoads() {
	}

	@Test
	void internalUserLookupRejectsMissingAndInvalidApiKeys() throws Exception {
		mockMvc.perform(get("/internal/users/25"))
			.andExpect(status().isUnauthorized());
		mockMvc.perform(get("/internal/users/25")
				.header("X-Service-API-Key", "invalid-key"))
			.andExpect(status().isUnauthorized());
	}

	@Test
	@Transactional
	void walletApiKeyCanCheckWhetherUserExists() throws Exception {
		User user = userRepository.saveAndFlush(
			new User("internal-check-" + System.nanoTime(), "unused-password", RoleEnum.USER)
		);

		mockMvc.perform(get("/internal/users/{userId}", user.getId())
				.header("X-Service-API-Key", WALLET_API_KEY))
			.andExpect(status().isNoContent());

		mockMvc.perform(get("/internal/users/999999999")
				.header("X-Service-API-Key", WALLET_API_KEY))
			.andExpect(status().isNotFound());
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
