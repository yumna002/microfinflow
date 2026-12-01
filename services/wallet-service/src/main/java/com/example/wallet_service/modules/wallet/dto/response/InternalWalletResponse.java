package com.example.wallet_service.modules.wallet.dto.response;

import com.example.wallet_service.modules.wallet.enums.WalletCurrency;
import java.math.BigDecimal;



public record InternalWalletResponse(Long id, BigDecimal balance, WalletCurrency currency) {
}
