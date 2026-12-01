package com.example.wallet_service.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;



class JwtConfigTests {

    private static final String ISSUER = "microfinflow-identity";
    private static final String AUDIENCE = "microfinflow";

    
    @Test
    void acceptsIdentityRs256TokensAndRejectsOtherKeysAndClaims() throws Exception {
        KeyPair identityKeys = generateKeyPair();
        JwtDecoder decoder = new JwtConfig().jwtDecoder(
            (RSAPublicKey) identityKeys.getPublic(),
            ISSUER,
            AUDIENCE
        );

        Jwt validToken = decoder.decode(createToken(identityKeys, ISSUER, AUDIENCE));
        assertEquals("RS256", validToken.getHeaders().get("alg"));
        assertEquals("42", validToken.getSubject());
        assertEquals(ISSUER, validToken.getClaims().get("iss"));
        assertEquals(List.of(AUDIENCE), validToken.getAudience());

        KeyPair otherKeys = generateKeyPair();
        assertThrows(JwtException.class, () -> decoder.decode(createToken(otherKeys, ISSUER, AUDIENCE)));
        assertThrows(JwtException.class, () -> decoder.decode(createToken(identityKeys, "wrong-issuer", AUDIENCE)));
        assertThrows(JwtException.class, () -> decoder.decode(createToken(identityKeys, ISSUER, "wrong-audience")));
    }

    @Test
    void convertsVerifiedJwtClaimsIntoWalletPrincipalAndAuthority() throws Exception {
        Instant now = Instant.now();
        Jwt jwt = Jwt.withTokenValue("verified-test-token")
            .header("alg", "RS256")
            .subject("42")
            .claim("userId", "42")
            .claim("userRole", "user")
            .issuedAt(now)
            .expiresAt(now.plusSeconds(60))
            .build();

        var authentication = new JwtAuthenticationConverter().convert(jwt);

        assertEquals(new AuthPrincipal(42L, "user"), authentication.getPrincipal());
        assertEquals("user", authentication.getAuthorities().iterator().next().getAuthority());
    }

    private String createToken(KeyPair keys, String issuer, String audience) {
        RSAKey rsaKey = new RSAKey.Builder((RSAPublicKey) keys.getPublic())
            .privateKey((RSAPrivateKey) keys.getPrivate())
            .keyID("finflow-rsa-1")
            .build();
        JwtEncoder encoder = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(rsaKey)));
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
            .issuer(issuer)
            .audience(List.of(audience))
            .subject("42")
            .issuedAt(now)
            .expiresAt(now.plusSeconds(60))
            .claim("userId", "42")
            .claim("userRole", "user")
            .build();
        return encoder.encode(
            JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS256).keyId("finflow-rsa-1").build(),
                claims
            )
        ).getTokenValue();
    }

    private KeyPair generateKeyPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        return generator.generateKeyPair();
    }
}
