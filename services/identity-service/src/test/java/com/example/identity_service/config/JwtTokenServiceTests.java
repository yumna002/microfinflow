package com.example.identity_service.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.example.identity_service.modules.auth.AuthService;
import com.example.identity_service.modules.auth.dto.request.LoginRequest;
import com.example.identity_service.modules.auth.dto.response.AuthResponse;
import com.example.identity_service.modules.auth.entity.AuthSession;
import com.example.identity_service.modules.auth.entity.User;
import com.example.identity_service.modules.auth.enums.RoleEnum;
import com.example.identity_service.modules.auth.repository.AuthSessionRepository;
import com.example.identity_service.modules.auth.repository.BlockedAccessTokenRepository;
import com.example.identity_service.modules.auth.repository.UserRepository;
import com.example.identity_service.modules.auth.utils.JwtTokenService;
import java.lang.reflect.Field;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.crypto.password.PasswordEncoder;

class JwtTokenServiceTests {

    @Test
    void successfulLoginGeneratesRs256AccessTokenWithConfiguredClaimsAndMatchingSignature() throws Exception {
        KeyPair keyPair = generateKeyPair();
        JwtConfig jwtConfig = new JwtConfig();
        JwtEncoder encoder = jwtConfig.jwtEncoder(
            (RSAPrivateKey) keyPair.getPrivate(),
            (RSAPublicKey) keyPair.getPublic()
        );
        JwtTokenService tokenService = new JwtTokenService(encoder, 15, "microfinflow-identity", "microfinflow");

        UserRepository userRepository = mock(UserRepository.class);
        AuthSessionRepository sessionRepository = mock(AuthSessionRepository.class);
        BlockedAccessTokenRepository blockedTokenRepository = mock(BlockedAccessTokenRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        User user = new User("customer", "encoded-password", RoleEnum.USER);
        setId(user, 42L);
        when(userRepository.findByUsername("customer")).thenReturn(java.util.Optional.of(user));
        when(passwordEncoder.matches("correct-password", "encoded-password")).thenReturn(true);
        when(sessionRepository.save(any(AuthSession.class))).thenAnswer(invocation -> {
            AuthSession session = invocation.getArgument(0);
            setId(session, 7L);
            return session;
        });

        AuthService authService = new AuthService(
            userRepository,
            sessionRepository,
            blockedTokenRepository,
            passwordEncoder,
            tokenService
        );
        AuthResponse response = authService.login(new LoginRequest("customer", "correct-password"));
        String token = response.accessToken();
        JwtDecoder matchingDecoder = jwtConfig.jwtDecoder((RSAPublicKey) keyPair.getPublic());
        Jwt decoded = matchingDecoder.decode(token);

        assertEquals("RS256", decoded.getHeaders().get("alg"));
        assertEquals(JwtConfig.KEY_ID, decoded.getHeaders().get("kid"));
        assertEquals("42", decoded.getSubject());
        assertEquals("microfinflow-identity", decoded.getClaimAsString("iss"));
        assertEquals(List.of("microfinflow"), decoded.getAudience());
        assertEquals("user", decoded.getClaimAsString("userRole"));
        assertEquals("7", decoded.getClaimAsString("sessionId"));

        KeyPair otherKeyPair = generateKeyPair();
        JwtDecoder differentDecoder = NimbusJwtDecoder.withPublicKey((RSAPublicKey) otherKeyPair.getPublic())
            .build();
        assertThrows(JwtException.class, () -> differentDecoder.decode(token));
    }

    private KeyPair generateKeyPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        return generator.generateKeyPair();
    }

    private void setId(Object entity, Long id) throws ReflectiveOperationException {
        Field idField = entity.getClass().getDeclaredField("id");
        idField.setAccessible(true);
        idField.set(entity, id);
    }
}
