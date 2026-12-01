package com.example.wallet_service.modules.wallet.entity;

import com.example.wallet_service.modules.wallet.enums.WalletReservationStatus;
import com.example.wallet_service.modules.wallet.enums.WalletReservationType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;



@Entity
@Table(
    name = "wallet_reservations",
    uniqueConstraints = @UniqueConstraint(
        name = "uk_wallet_reservations_wallet_reference",
        columnNames = {"wallet_id", "reference"}
    )
)
public class WalletReservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
        name = "wallet_id",
        nullable = false,
        foreignKey = @ForeignKey(name = "fk_wallet_reservations_wallet_id")
    )
    private Wallet wallet;

    @Column(nullable = false, length = 100)
    private String reference;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "reservation_type", nullable = false, length = 20)
    private WalletReservationType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "reservation_status", nullable = false, length = 20)
    private WalletReservationStatus status;

    protected WalletReservation() {
    }

    public WalletReservation(
        Wallet wallet,
        String reference,
        BigDecimal amount,
        WalletReservationType type
    ) {
        this.wallet = wallet;
        this.reference = reference;
        this.amount = amount;
        this.type = type;
        this.status = WalletReservationStatus.ACTIVE;
    }

    public boolean matches(BigDecimal amount, WalletReservationType type) {
        return this.type == type && this.amount.compareTo(amount) == 0;
    }

    public void complete() {
        status = WalletReservationStatus.COMPLETED;
    }

    public void release() {
        status = WalletReservationStatus.RELEASED;
    }

    public WalletReservationType getType() {
        return type;
    }

    public WalletReservationStatus getStatus() {
        return status;
    }

    public BigDecimal getAmount() {
        return amount;
    }
}
