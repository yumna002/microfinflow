package com.example.money_movement_service.modules.payment.provider;



public record PaymentResult(
    PaymentStatus paymentStatus,
    String providerReference,
    String failureReason
) {

    //create a successful payment result
    public static PaymentResult success(String providerReference) {
        return new PaymentResult(PaymentStatus.SUCCESS, providerReference, null);
    }
}
