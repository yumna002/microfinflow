package com.example.wallet_service.modules.wallet.entity;

import com.example.wallet_service.modules.wallet.dto.request.InternalWalletTransferRequest;
import com.example.wallet_service.modules.wallet.enums.WalletCurrency;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.Instant;



@Entity
@Table(
    name = "wallet_transfers",
    uniqueConstraints = @UniqueConstraint(name = "uk_wallet_transfers_reference", columnNames = "reference")
)
public class WalletTransfer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sender_user_id", nullable = false)
    private Long senderUserId;

    @Column(name = "sender_wallet_id", nullable = false)
    private Long senderWalletId;

    @Column(name = "receiver_user_id", nullable = false)
    private Long receiverUserId;

    @Column(name = "receiver_wallet_id", nullable = false)
    private Long receiverWalletId;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 3)
    private WalletCurrency currency;

    @Column(nullable = false, length = 40)
    private String reference;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected WalletTransfer() {
    }

    public WalletTransfer(
        Long senderUserId,
        Long senderWalletId,
        Long receiverUserId,
        Long receiverWalletId,
        BigDecimal amount,
        WalletCurrency currency,
        String reference
    ) {
        this.senderUserId = senderUserId;
        this.senderWalletId = senderWalletId;
        this.receiverUserId = receiverUserId;
        this.receiverWalletId = receiverWalletId;
        this.amount = amount;
        this.currency = currency;
        this.reference = reference;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public boolean matches(InternalWalletTransferRequest request) {
        return senderUserId.equals(request.senderUserId())
            && receiverUserId.equals(request.receiverUserId())
            && amount.compareTo(request.amount()) == 0
            && currency.name().equals(request.currency());
    }

    public Long getSenderWalletId() {
        return senderWalletId;
    }

    public Long getReceiverWalletId() {
        return receiverWalletId;
    }

    public WalletCurrency getCurrency() {
        return currency;
    }
}
