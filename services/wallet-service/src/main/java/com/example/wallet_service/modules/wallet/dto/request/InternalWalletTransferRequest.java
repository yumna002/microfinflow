package com.example.wallet_service.modules.wallet.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;



public record InternalWalletTransferRequest(
    @NotNull @Positive Long senderUserId,
    @NotNull @Positive Long receiverUserId,
    @NotBlank @Size(max = 40) String reference,
    @NotNull
    @DecimalMin(value = "0.00", inclusive = false)
    @Digits(integer = 17, fraction = 2) BigDecimal amount,
    @NotBlank @Size(max = 3) String currency
) {
}
