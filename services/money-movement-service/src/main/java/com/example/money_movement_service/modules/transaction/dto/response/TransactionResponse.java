package com.example.money_movement_service.modules.transaction.dto.response;

import com.example.money_movement_service.common.enums.Currency;
import com.example.money_movement_service.modules.transaction.enums.TransactionStatus;
import com.example.money_movement_service.modules.transaction.enums.TransactionType;
import java.math.BigDecimal;
import java.time.Instant;

public record TransactionResponse(
    String reference,
    TransactionType transactionType,
    BigDecimal amount,
    Currency currency,
    TransactionStatus transactionStatus,
    String providerReference,
    String failureReason,
    Instant createdAt,
    Instant updatedAt
) {
}
