package com.example.money_movement_service.messaging.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String EXCHANGE = "wallet.exchange";

    public static final String QUEUE = "wallet.queue";

    public static final String ROUTING_KEY = "wallet.transfer.created";

    @Bean
    public MessageConverter messageConverter() {
        return new JacksonJsonMessageConverter();
    }

    @Bean
    public TopicExchange walletExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    public Queue walletQueue() {
        return new Queue(QUEUE, true);
    }

    @Bean
    public Binding walletBinding(
            Queue walletQueue,
            TopicExchange walletExchange
    ) {
        return BindingBuilder
                .bind(walletQueue)
                .to(walletExchange)
                .with(ROUTING_KEY);
    }
}
