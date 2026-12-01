package com.example.wallet_service.modules.wallet.repository;

import com.example.wallet_service.modules.wallet.entity.WalletReservation;
import com.example.wallet_service.modules.wallet.enums.WalletReservationStatus;
import com.example.wallet_service.modules.wallet.enums.WalletReservationType;
import java.math.BigDecimal;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;



public interface WalletReservationRepository extends JpaRepository<WalletReservation, Long> {

    Optional<WalletReservation> findByWallet_IdAndReference(Long walletId, String reference);

    @Query("""
        select coalesce(sum(reservation.amount), 0)
        from WalletReservation reservation
        where reservation.wallet.id = :walletId
            and reservation.type = :type
            and reservation.status = :status
        """)
    BigDecimal sumAmountsByWalletIdAndTypeAndStatus(
        @Param("walletId") Long walletId,
        @Param("type") WalletReservationType type,
        @Param("status") WalletReservationStatus status
    );
}
