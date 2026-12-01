package com.example.wallet_service.modules.wallet.dto.request;

import com.example.wallet_service.modules.wallet.enums.WalletReservationType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;



public record WalletReservationRequest(
    @NotBlank @Size(max = 100) String reference,
    @NotNull
    @DecimalMin(value = "0.00", inclusive = false)
    @Digits(integer = 17, fraction = 2) BigDecimal amount,
    @NotBlank @Size(max = 3) String currency,
    @NotNull WalletReservationType type
) {
}
