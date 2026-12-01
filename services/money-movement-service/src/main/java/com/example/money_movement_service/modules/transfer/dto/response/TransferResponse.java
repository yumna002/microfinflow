package com.example.money_movement_service.modules.transfer.dto.response;

import com.example.money_movement_service.common.enums.Currency;
import com.example.money_movement_service.modules.transfer.enums.TransferStatus;
import java.math.BigDecimal;
import java.time.Instant;



//represent transfer details returned by the transfer API
public record TransferResponse(
    String reference,
    Long senderUserId,
    Long receiverUserId,
    BigDecimal amount,
    Currency currency,
    TransferStatus transferStatus,
    Instant createdAt,
    Instant updatedAt
) {
}
