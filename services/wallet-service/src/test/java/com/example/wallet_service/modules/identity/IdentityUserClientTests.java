package com.example.wallet_service.modules.identity;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class IdentityUserClientTests {

    @Test
    void sendsServiceApiKeyAndReturnsTrueWhenIdentityFindsUser() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        IdentityUserClient client = new IdentityUserClient(builder, "http://identity.test", "wallet-secret");

        server.expect(requestTo("http://identity.test/internal/users/25"))
            .andExpect(method(HttpMethod.GET))
            .andExpect(header("X-Service-API-Key", "wallet-secret"))
            .andRespond(withStatus(HttpStatus.NO_CONTENT));

        assertTrue(client.userExists(25));
        server.verify();
    }

    @Test
    void returnsFalseWhenIdentityDoesNotFindUser() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        IdentityUserClient client = new IdentityUserClient(builder, "http://identity.test", "wallet-secret");

        server.expect(requestTo("http://identity.test/internal/users/25"))
            .andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertFalse(client.userExists(25));
        server.verify();
    }
}
