package com.example.money_movement_service.modules.payment.provider;

import com.example.money_movement_service.modules.transaction.entity.Transaction;
import java.util.UUID;
import org.springframework.stereotype.Component;



@Component
public class SimulatedPaymentProvider implements PaymentProvider {

    @Override
    public PaymentResult deposit(Transaction transaction) {
        //simulate deposit processing
        return PaymentResult.success(generateProviderReference());
    }

    @Override
    public PaymentResult withdraw(Transaction transaction) {
        //simulate withdrawal processing
        return PaymentResult.success(generateProviderReference());
    }

    private String generateProviderReference() {
        //generate a unique simulated provider reference
        return "SIM-" + UUID.randomUUID();
    }
}
