package com.example.wallet_service.messaging.consumer;

import com.example.wallet_service.messaging.config.RabbitMQConfig;
import com.example.wallet_service.messaging.event.TransferCreatedEvent;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;



@Service
public class ConsumerService {

    @RabbitListener(queues = RabbitMQConfig.QUEUE)
    public void consumeTransferCreatedEvent(TransferCreatedEvent event) {

        System.out.println("================================");

        System.out.println("Event received by Wallet!");

        System.out.println("Event ID: " + event.eventId());
        System.out.println("Reference: " + event.reference());
        System.out.println("Sender: " + event.senderUserId());
        System.out.println("Receiver: " + event.receiverUserId());
        System.out.println("Amount: " + event.amount());
        System.out.println("Currency: " + event.currency());

        System.out.println("================================");
    }
}
