package com.example.money_movement_service.messaging.producer;

import com.example.money_movement_service.messaging.config.RabbitMQConfig;
import com.example.money_movement_service.messaging.event.TransferCreatedEvent;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;



@Service
public class ProducerService {

    private final RabbitTemplate rabbitTemplate;

    public ProducerService(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publishTransferCreatedEvent() {

        TransferCreatedEvent event = new TransferCreatedEvent(
                UUID.randomUUID(),
                "TRANSFER-TEST-001",
                1L,
                2L,
                new BigDecimal("100.00"),
                "USD",
                Instant.now()
        );

        rabbitTemplate.convertAndSend(
                RabbitMQConfig.EXCHANGE,
                RabbitMQConfig.ROUTING_KEY,
                event
        );

        System.out.println("Event published: " + event);
    }
}
