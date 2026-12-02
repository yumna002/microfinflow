package com.example.money_movement_service.messaging.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;



public record TransferCreatedEvent(
        UUID eventId,
        String reference,
        Long senderUserId,
        Long receiverUserId,
        BigDecimal amount,
        String currency,
        Instant createdAt
) {
}
