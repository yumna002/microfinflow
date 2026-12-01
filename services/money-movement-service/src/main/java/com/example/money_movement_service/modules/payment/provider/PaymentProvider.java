package com.example.money_movement_service.modules.payment.provider;

import com.example.money_movement_service.modules.transaction.entity.Transaction;



public interface PaymentProvider {

    //process a deposit through the payment provider
    PaymentResult deposit(Transaction transaction);

    //process a withdrawal through the payment provider
    PaymentResult withdraw(Transaction transaction);
}
