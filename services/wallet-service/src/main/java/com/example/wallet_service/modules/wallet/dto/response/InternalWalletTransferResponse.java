package com.example.wallet_service.modules.wallet.dto.response;



public record InternalWalletTransferResponse(Long senderWalletId, Long receiverWalletId, String currency) {
}
