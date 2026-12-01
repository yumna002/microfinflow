package com.example.wallet_service;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.example.wallet_service.modules.identity.IdentityUserClient;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class WalletServiceApplicationTests {

	private static final String WALLET_API_KEY = "test-wallet-identity-api-key";
	private static final String MONEY_MOVEMENT_API_KEY = "test-money-movement-wallet-api-key";
	private static final KeyPair TEST_KEY_PAIR = generateTestKeyPair();
	private static final Path TEST_PUBLIC_KEY = createTestPublicKey(TEST_KEY_PAIR);

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private IdentityUserClient identityUserClient;

	@DynamicPropertySource
	static void jwtProperties(DynamicPropertyRegistry registry) {
		registry.add("auth.jwt.public-key-location", () -> TEST_PUBLIC_KEY.toUri().toString());
		registry.add("wallet.identity.service.base-url", () -> "http://localhost:8081");
		registry.add("wallet.identity.service.api-key", () -> WALLET_API_KEY);
		registry.add("wallet.money-movement.service.api-key", () -> MONEY_MOVEMENT_API_KEY);
	}

	@Test
	void contextLoads() {
	}

	@Test
	void walletEndpointRejectsRequestsWithoutBearerToken() throws Exception {
		mockMvc.perform(get("/api/v1/wallet"))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void internalWalletEndpointRejectsRequestsWithoutServiceApiKey() throws Exception {
		mockMvc.perform(get("/internal/wallets/25"))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void internalWalletEndpointAcceptsMoneyMovementServiceApiKey() throws Exception {
		mockMvc.perform(post("/internal/wallets/999999999/reservations")
				.header("X-Service-API-Key", MONEY_MOVEMENT_API_KEY)
				.contentType("application/json")
				.content("""
					{
						"reference": "TXN-missing-wallet",
						"amount": 1.00,
						"currency": "USD",
						"type": "DEPOSIT"
					}
					"""))
			.andExpect(status().isNotFound());
	}

	@Test
	@Transactional
	void validIdentityTokenAuthenticatesLocallyAndCreatesWallet() throws Exception {
		long userId = Math.abs(System.nanoTime()) + 1;
		when(identityUserClient.userExists(userId)).thenReturn(true);
		mockMvc.perform(post("/api/v1/wallet")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + createAccessToken(userId)))
			.andExpect(status().isCreated());
	}

	@Test
	void walletCreationRejectsUsersNotFoundByIdentityService() throws Exception {
		long userId = Math.abs(System.nanoTime()) + 1;
		when(identityUserClient.userExists(userId)).thenReturn(false);

		mockMvc.perform(post("/api/v1/wallet")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + createAccessToken(userId)))
			.andExpect(status().isNotFound());
	}

	private static KeyPair generateTestKeyPair() {
		try {
			KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
			generator.initialize(2048);
			return generator.generateKeyPair();
		} catch (GeneralSecurityException exception) {
			throw new ExceptionInInitializerError(exception);
		}
	}

	private static Path createTestPublicKey(KeyPair keyPair) {
		try {
			Path keyFile = Files.createTempFile("wallet-test-public-", ".pem");
			String pem = "-----BEGIN PUBLIC KEY-----\n"
				+ Base64.getMimeEncoder(64, new byte[] {'\n'}).encodeToString(keyPair.getPublic().getEncoded())
				+ "\n-----END PUBLIC KEY-----\n";
			Files.writeString(keyFile, pem);
			keyFile.toFile().deleteOnExit();
			return keyFile;
		} catch (IOException exception) {
			throw new ExceptionInInitializerError(exception);
		}
	}

	private String createAccessToken(long userId) {
		RSAKey rsaKey = new RSAKey.Builder((RSAPublicKey) TEST_KEY_PAIR.getPublic())
			.privateKey((RSAPrivateKey) TEST_KEY_PAIR.getPrivate())
			.keyID("finflow-rsa-1")
			.build();
		NimbusJwtEncoder encoder = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(rsaKey)));
		Instant now = Instant.now();
		JwtClaimsSet claims = JwtClaimsSet.builder()
			.issuer("microfinflow-identity")
			.audience(List.of("microfinflow"))
			.subject(Long.toString(userId))
			.issuedAt(now)
			.expiresAt(now.plusSeconds(60))
			.claim("userId", Long.toString(userId))
			.claim("userRole", "user")
			.build();
		return encoder.encode(
			JwtEncoderParameters.from(
				JwsHeader.with(SignatureAlgorithm.RS256).keyId("finflow-rsa-1").build(),
				claims
			)
		).getTokenValue();
	}

}
