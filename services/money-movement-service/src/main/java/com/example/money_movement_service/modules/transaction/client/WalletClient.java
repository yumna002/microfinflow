package com.example.money_movement_service.modules.transaction.client;

import com.example.money_movement_service.common.enums.Currency;
import com.example.money_movement_service.modules.transaction.TransactionException;
import java.math.BigDecimal;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;



@Component
public class WalletClient {

    private static final String API_KEY_HEADER = "X-Service-API-Key";

    private final RestClient restClient;
    private final String apiKey;

    public WalletClient(
        RestClient.Builder restClientBuilder,
        @Value("${services.wallet.base-url}") String baseUrl,
        @Value("${services.wallet.api-key}") String apiKey
    ) {
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalStateException("The wallet service base URL must be configured");
        }
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("The money-movement-to-wallet service API key must be configured");
        }
        restClient = restClientBuilder.baseUrl(baseUrl).build();
        this.apiKey = apiKey;
    }


    public WalletAccount reserveDeposit(
        Long userId,
        String reference,
        BigDecimal amount,
        Currency currency
    ) {
        return reserve(userId, reference, amount, currency, ReservationType.DEPOSIT);
    }

    public WalletAccount reserveWithdrawal(
        Long userId,
        String reference,
        BigDecimal amount,
        Currency currency
    ) {
        return reserve(userId, reference, amount, currency, ReservationType.WITHDRAWAL);
    }

    public WalletTransfer transfer(
        Long senderUserId,
        Long receiverUserId,
        String reference,
        BigDecimal amount,
        Currency currency
    ) {
        WalletTransferRequest request = new WalletTransferRequest(
            senderUserId,
            receiverUserId,
            reference,
            amount,
            currency.name()
        );
        WalletTransfer transfer = execute(() -> restClient.post()
            .uri("/internal/wallets/transfers")
            .header(API_KEY_HEADER, apiKey)
            .body(request)
            .retrieve()
            .body(WalletTransfer.class));
        if (transfer == null
            || transfer.senderWalletId() == null
            || transfer.receiverWalletId() == null
            || !currency.name().equals(transfer.currency())) {
            throw new TransactionException(HttpStatus.BAD_GATEWAY, "Wallet service returned an invalid transfer response");
        }
        return transfer;
    }

    public void completeReservation(Long userId, String reference) {
        execute(() -> {
            restClient.post()
                .uri("/internal/wallets/{userId}/reservations/{reference}/complete", userId, reference)
                .header(API_KEY_HEADER, apiKey)
                .retrieve()
                .toBodilessEntity();
            return null;
        });
    }

    public void releaseReservation(Long userId, String reference) {
        execute(() -> {
            restClient.delete()
                .uri("/internal/wallets/{userId}/reservations/{reference}", userId, reference)
                .header(API_KEY_HEADER, apiKey)
                .retrieve()
                .toBodilessEntity();
            return null;
        });
    }

    private WalletAccount reserve(
        Long userId,
        String reference,
        BigDecimal amount,
        Currency currency,
        ReservationType type
    ) {
        ReservationRequest request = new ReservationRequest(reference, amount, currency.name(), type);
        try {
            WalletAccount wallet = execute(() -> restClient.post()
                .uri("/internal/wallets/{userId}/reservations", userId)
                .header(API_KEY_HEADER, apiKey)
                .body(request)
                .retrieve()
                .body(WalletAccount.class));
            if (wallet == null || wallet.id() == null) {
                throw new TransactionException(HttpStatus.BAD_GATEWAY, "Wallet service returned an invalid response");
            }
            return wallet;
        } catch (TransactionException exception) {
            if (exception.getStatus().is5xxServerError()) {
                try {
                    releaseReservation(userId, reference);
                } catch (TransactionException compensationException) {
                    exception.addSuppressed(compensationException);
                }
            }
            throw exception;
        }
    }

    private <T> T execute(Supplier<T> request) {
        try {
            return request.get();
        } catch (RestClientResponseException exception) {
            throw mapResponseException(exception);
        } catch (ResourceAccessException exception) {
            throw new TransactionException(HttpStatus.SERVICE_UNAVAILABLE, "Wallet service is unavailable");
        }
    }

    private TransactionException mapResponseException(RestClientResponseException exception) {
        HttpStatus status = switch (exception.getStatusCode().value()) {
            case 404 -> HttpStatus.NOT_FOUND;
            case 409 -> HttpStatus.CONFLICT;
            case 400, 422 -> HttpStatus.UNPROCESSABLE_ENTITY;
            default -> HttpStatus.BAD_GATEWAY;
        };
        return new TransactionException(
            status,
            "Wallet service request failed with status " + exception.getStatusCode().value()
        );
    }

    private enum ReservationType {
        DEPOSIT,
        WITHDRAWAL
    }

    private record ReservationRequest(
        String reference,
        BigDecimal amount,
        String currency,
        ReservationType type
    ) {
    }

    private record WalletTransferRequest(
        Long senderUserId,
        Long receiverUserId,
        String reference,
        BigDecimal amount,
        String currency
    ) {
    }

    public record WalletAccount(Long id, BigDecimal balance, String currency) {
    }

    public record WalletTransfer(Long senderWalletId, Long receiverWalletId, String currency) {
    }
}
