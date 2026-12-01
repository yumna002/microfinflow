package com.example.money_movement_service.security;

import java.util.List;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;



@Component
public class JwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        String subject = jwt.getSubject();
        Object userIdClaim = jwt.getClaims().get("userId");
        Object roleClaim = jwt.getClaims().get("userRole");
        if (!(userIdClaim instanceof String userIdValue)
            || !userIdValue.equals(subject)
            || !(roleClaim instanceof String role)
            || !List.of("user", "admin").contains(role)) {
            throw new BadCredentialsException("Invalid access token");
        }

        Long userId;
        try {
            userId = Long.valueOf(subject);
        } catch (NumberFormatException exception) {
            throw new BadCredentialsException("Invalid access token", exception);
        }
        if (userId <= 0) {
            throw new BadCredentialsException("Invalid access token");
        }

        AuthPrincipal principal = new AuthPrincipal(userId, role);
        return UsernamePasswordAuthenticationToken.authenticated(
            principal,
            null,
            List.of(new SimpleGrantedAuthority(role))
        );
    }
}
