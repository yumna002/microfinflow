package com.example.wallet_service.modules.identity;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

@Component
public class IdentityUserClient {

    private static final String API_KEY_HEADER = "X-Service-API-Key";

    private final RestClient restClient;
    private final String apiKey;

    public IdentityUserClient(
        RestClient.Builder restClientBuilder,
        @Value("${wallet.identity.service.base-url}") String baseUrl,
        @Value("${wallet.identity.service.api-key}") String apiKey
    ) {
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalStateException("The identity service base URL must be configured");
        }
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("The wallet-to-identity service API key must be configured");
        }
        this.restClient = restClientBuilder.baseUrl(baseUrl).build();
        this.apiKey = apiKey;
    }

    public boolean userExists(long userId) {
        try {
            restClient.get()
                .uri("/internal/users/{userId}", userId)
                .header(API_KEY_HEADER, apiKey)
                .retrieve()
                .toBodilessEntity();
            return true;
        } catch (HttpClientErrorException.NotFound exception) {
            return false;
        }
    }
}
