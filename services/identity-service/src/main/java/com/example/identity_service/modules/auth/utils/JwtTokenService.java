package com.example.identity_service.modules.auth.utils;

import com.example.identity_service.config.JwtConfig;
import com.example.identity_service.modules.auth.entity.AuthSession;
import com.example.identity_service.modules.auth.entity.User;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;

@Service
public class JwtTokenService {

    private final JwtEncoder jwtEncoder;
    private final long accessTokenMinutes;
    private final String issuer;
    private final String audience;

    public JwtTokenService(
        JwtEncoder jwtEncoder,
        @Value("${auth.jwt.access-token-minutes:15}") long accessTokenMinutes,
        @Value("${auth.jwt.issuer}") String issuer,
        @Value("${auth.jwt.audience}") String audience
    ) {
        if (accessTokenMinutes <= 0) {
            throw new IllegalArgumentException("Access token lifetime must be positive");
        }
        this.jwtEncoder = jwtEncoder;
        this.accessTokenMinutes = accessTokenMinutes;
        this.issuer = issuer;
        this.audience = audience;
    }

    public String generateAccessToken(User user, AuthSession session) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
            .issuer(issuer)
            .audience(List.of(audience))
            .issuedAt(now)
            .expiresAt(now.plus(accessTokenMinutes, ChronoUnit.MINUTES))
            .subject(user.getId().toString())
            .id(UUID.randomUUID().toString())
            .claim("userId", user.getId().toString())
            .claim("userRole", user.getRole().authority())
            .claim("sessionId", session.getId().toString())
            .claim("userTokenVersion", user.getTokenVersion())
            .build();

        return jwtEncoder.encode(
            JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS256)
                    .keyId(JwtConfig.KEY_ID)
                    .build(),
                claims
            )
        ).getTokenValue();
    }
}
