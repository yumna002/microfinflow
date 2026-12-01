package com.example.wallet_service.modules.wallet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.wallet_service.modules.identity.IdentityUserClient;
import com.example.wallet_service.modules.wallet.dto.request.WalletReservationRequest;
import com.example.wallet_service.modules.wallet.entity.Wallet;
import com.example.wallet_service.modules.wallet.entity.WalletReservation;
import com.example.wallet_service.modules.wallet.enums.WalletReservationStatus;
import com.example.wallet_service.modules.wallet.enums.WalletReservationType;
import com.example.wallet_service.modules.wallet.repository.WalletRepository;
import com.example.wallet_service.modules.wallet.repository.WalletReservationRepository;
import com.example.wallet_service.modules.wallet.dto.request.DepositRequest;
import com.example.wallet_service.security.AuthPrincipal;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

class WalletReservationServiceTests {

    private final WalletRepository walletRepository = mock(WalletRepository.class);
    private final WalletReservationRepository reservationRepository = mock(WalletReservationRepository.class);
    private final IdentityUserClient identityUserClient = mock(IdentityUserClient.class);
    private final WalletService walletService = new WalletService(
        walletRepository,
        reservationRepository,
        identityUserClient
    );

    private Wallet wallet;

    @BeforeEach
    void setUp() {
        wallet = new Wallet(25L);
        ReflectionTestUtils.setField(wallet, "id", 7L);
        when(walletRepository.findByUserIdForUpdate(25L)).thenReturn(Optional.of(wallet));
    }

    @Test
    void withdrawalReservationDebitsWalletAndReleaseRestoresItOnce() {
        wallet.deposit(new BigDecimal("50.00"));
        when(reservationRepository.findByWallet_IdAndReference(7L, "TXN-1"))
            .thenReturn(Optional.empty());

        walletService.reserveForMoneyMovement(
            25L,
            new WalletReservationRequest(
                "TXN-1",
                new BigDecimal("15.00"),
                "USD",
                WalletReservationType.WITHDRAWAL
            )
        );

        assertEquals(new BigDecimal("35.00"), wallet.getBalance());
        verify(reservationRepository).saveAndFlush(any(WalletReservation.class));

        WalletReservation reservation = new WalletReservation(
            wallet,
            "TXN-1",
            new BigDecimal("15.00"),
            WalletReservationType.WITHDRAWAL
        );
        when(reservationRepository.findByWallet_IdAndReference(7L, "TXN-1"))
            .thenReturn(Optional.of(reservation));

        walletService.releaseReservationForMoneyMovement(25L, "TXN-1");
        walletService.releaseReservationForMoneyMovement(25L, "TXN-1");

        assertEquals(new BigDecimal("50.00"), wallet.getBalance());
        assertEquals(WalletReservationStatus.RELEASED, reservation.getStatus());
    }

    @Test
    void withdrawalReservationRejectsInsufficientBalance() {
        when(reservationRepository.findByWallet_IdAndReference(7L, "TXN-2"))
            .thenReturn(Optional.empty());

        WalletException exception = assertThrows(
            WalletException.class,
            () -> walletService.reserveForMoneyMovement(
                25L,
                new WalletReservationRequest(
                    "TXN-2",
                    new BigDecimal("15.00"),
                    "USD",
                    WalletReservationType.WITHDRAWAL
                )
            )
        );

        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, exception.getStatus());
        assertEquals(BigDecimal.ZERO, wallet.getBalance());
        verify(reservationRepository, never()).saveAndFlush(any(WalletReservation.class));
    }

    @Test
    void directDepositRespectsCapacityReservedForPendingTransactions() {
        BigDecimal maxBalance = new BigDecimal("99999999999999999.99");
        wallet.deposit(maxBalance.subtract(new BigDecimal("10.00")));
        when(reservationRepository.sumAmountsByWalletIdAndTypeAndStatus(
            7L,
            WalletReservationType.DEPOSIT,
            WalletReservationStatus.ACTIVE
        )).thenReturn(new BigDecimal("5.00"));

        WalletException exception = assertThrows(
            WalletException.class,
            () -> walletService.addToWallet(
                new AuthPrincipal(25L, "user"),
                new DepositRequest(new BigDecimal("6.00"))
            )
        );

        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, exception.getStatus());
        assertEquals(maxBalance.subtract(new BigDecimal("10.00")), wallet.getBalance());
        verify(walletRepository, never()).flush();
    }
}
