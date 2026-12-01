package com.example.money_movement_service.modules.transfer.entity;

import com.example.money_movement_service.common.enums.Currency;
import com.example.money_movement_service.modules.transfer.enums.TransferStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.Instant;



//represent an atomic transfer between two wallets
@Entity
@Table(
    name = "transfers",
    uniqueConstraints = @UniqueConstraint(name = "uk_transfers_reference", columnNames = "reference")
)
public class Transfer {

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
    private Currency currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "transfer_status", nullable = false, length = 20)
    private TransferStatus transferStatus;

    @Column(nullable = false, length = 40)
    private String reference;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Transfer() {
    }

    //create a transfer with participant IDs, amount, currency, status, and reference
    public Transfer(
        Long senderUserId,
        Long senderWalletId,
        Long receiverUserId,
        Long receiverWalletId,
        BigDecimal amount,
        Currency currency,
        TransferStatus transferStatus,
        String reference
    ) {
        this.senderUserId = senderUserId;
        this.senderWalletId = senderWalletId;
        this.receiverUserId = receiverUserId;
        this.receiverWalletId = receiverWalletId;
        this.amount = amount;
        this.currency = currency;
        this.transferStatus = transferStatus;
        this.reference = reference;
    }

    //initialize timestamps when the transfer is first persisted
    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    //refresh the update timestamp when the transfer changes
    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Long getSenderUserId() {
        return senderUserId;
    }

    public Long getSenderWalletId() {
        return senderWalletId;
    }

    public Long getReceiverUserId() {
        return receiverUserId;
    }

    public Long getReceiverWalletId() {
        return receiverWalletId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public Currency getCurrency() {
        return currency;
    }

    public TransferStatus getTransferStatus() {
        return transferStatus;
    }

    public String getReference() {
        return reference;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
