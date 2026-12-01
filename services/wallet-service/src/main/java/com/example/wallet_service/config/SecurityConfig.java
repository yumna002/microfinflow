package com.example.wallet_service.config;

import com.example.wallet_service.security.JwtAuthenticationConverter;
import com.example.wallet_service.security.MoneyMovementApiKeyAuthenticationFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;



@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(
        HttpSecurity http,
        JwtAuthenticationConverter jwtAuthenticationConverter,
        @Value("${wallet.money-movement.service.api-key}") String moneyMovementServiceApiKey
    ) throws Exception {
        http
            .authorizeHttpRequests(authorize -> authorize
                .requestMatchers(
                    "/swagger-ui/**",
                    "/swagger-ui.html",
                    "/v3/api-docs/**",
                    "/actuator/health"
                ).permitAll()
                .requestMatchers("/internal/**").hasAuthority(
                    MoneyMovementApiKeyAuthenticationFilter.SERVICE_AUTHORITY
                )
                .requestMatchers("/api/v1/wallet/**").hasAuthority("user")
                .anyRequest().authenticated()
            )
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .oauth2ResourceServer(resourceServer -> resourceServer
                .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter))
            )
            .addFilterBefore(
                new MoneyMovementApiKeyAuthenticationFilter(moneyMovementServiceApiKey),
                BearerTokenAuthenticationFilter.class
            );
        return http.build();
    }
}
