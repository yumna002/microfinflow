package com.example.identity_service.modules.auth.utils;

import com.example.identity_service.modules.auth.entity.AuthSession;
import com.example.identity_service.modules.auth.entity.User;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;



@Service
public class JwtTokenService {

    private final JwtEncoder jwtEncoder;
    private final long accessTokenMinutes;

    public JwtTokenService(
        JwtEncoder jwtEncoder,
        @Value("${auth.jwt.access-token-minutes:15}") long accessTokenMinutes
    ) {
        if (accessTokenMinutes <= 0) {
            throw new IllegalArgumentException("Access token lifetime must be positive");
        }
        this.jwtEncoder = jwtEncoder;
        this.accessTokenMinutes = accessTokenMinutes;
    }

    
    public String generateAccessToken(User user, AuthSession session) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
            .issuer("finflow")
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
                JwsHeader.with(MacAlgorithm.HS256).build(),
                claims
            )
        ).getTokenValue();
    }
}
