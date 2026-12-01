package com.example.money_movement_service.modules.transaction.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.example.money_movement_service.common.enums.Currency;
import com.example.money_movement_service.modules.transaction.TransactionException;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class WalletClientTests {

    @Test
    void reservesWalletFundsUsingTheServiceApiKey() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        WalletClient client = new WalletClient(builder, "http://wallet.test", "movement-secret");

        server.expect(requestTo("http://wallet.test/internal/wallets/25/reservations"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(header("X-Service-API-Key", "movement-secret"))
            .andExpect(content().json("""
                {
                  "reference": "TXN-1",
                  "amount": 12.50,
                  "currency": "USD",
                  "type": "DEPOSIT"
                }
                """))
            .andRespond(withSuccess(
                "{\"id\":7,\"balance\":20.00,\"currency\":\"USD\"}",
                MediaType.APPLICATION_JSON
            ));

        WalletClient.WalletAccount wallet = client.reserveDeposit(
            25L,
            "TXN-1",
            new BigDecimal("12.50"),
            Currency.USD
        );

        assertEquals(7L, wallet.id());
        assertEquals("USD", wallet.currency());
        server.verify();
    }

    @Test
    void mapsWalletServiceBalanceRejectionsToUnprocessableEntity() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        WalletClient client = new WalletClient(builder, "http://wallet.test", "movement-secret");

        server.expect(requestTo("http://wallet.test/internal/wallets/25/reservations"))
            .andRespond(withStatus(HttpStatus.UNPROCESSABLE_ENTITY));

        TransactionException exception = assertThrows(
            TransactionException.class,
            () -> client.reserveWithdrawal(
                25L,
                "TXN-2",
                new BigDecimal("12.50"),
                Currency.USD
            )
        );

        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, exception.getStatus());
        server.verify();
    }

    @Test
    void releasesReservationWhenWalletServiceFailsAfterHandlingReservation() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        WalletClient client = new WalletClient(builder, "http://wallet.test", "movement-secret");

        server.expect(requestTo("http://wallet.test/internal/wallets/25/reservations"))
            .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));
        server.expect(requestTo("http://wallet.test/internal/wallets/25/reservations/TXN-3"))
            .andExpect(method(HttpMethod.DELETE))
            .andExpect(header("X-Service-API-Key", "movement-secret"))
            .andRespond(withStatus(HttpStatus.NO_CONTENT));

        TransactionException exception = assertThrows(
            TransactionException.class,
            () -> client.reserveDeposit(
                25L,
                "TXN-3",
                new BigDecimal("12.50"),
                Currency.USD
            )
        );

        assertEquals(HttpStatus.BAD_GATEWAY, exception.getStatus());
        server.verify();
    }

    @Test
    void transfersBetweenWalletsThroughTheInternalWalletApi() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        WalletClient client = new WalletClient(builder, "http://wallet.test", "movement-secret");

        server.expect(requestTo("http://wallet.test/internal/wallets/transfers"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(header("X-Service-API-Key", "movement-secret"))
            .andExpect(content().json("""
                {
                  "senderUserId": 25,
                  "receiverUserId": 26,
                  "reference": "TRF-1",
                  "amount": 12.50,
                  "currency": "USD"
                }
                """))
            .andRespond(withSuccess(
                "{\"senderWalletId\":7,\"receiverWalletId\":8,\"currency\":\"USD\"}",
                MediaType.APPLICATION_JSON
            ));

        WalletClient.WalletTransfer transfer = client.transfer(
            25L,
            26L,
            "TRF-1",
            new BigDecimal("12.50"),
            Currency.USD
        );

        assertEquals(7L, transfer.senderWalletId());
        assertEquals(8L, transfer.receiverWalletId());
        assertEquals("USD", transfer.currency());
        server.verify();
    }
}
