package com.example.wallet_service.modules.wallet;

import com.example.wallet_service.modules.wallet.dto.request.WalletReservationRequest;
import com.example.wallet_service.modules.wallet.dto.request.InternalWalletTransferRequest;
import com.example.wallet_service.modules.wallet.dto.response.InternalWalletResponse;
import com.example.wallet_service.modules.wallet.dto.response.InternalWalletTransferResponse;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;



@Hidden
@RestController
@RequestMapping("/internal/wallets")
public class InternalWalletController {

    private final WalletService walletService;

    public InternalWalletController(WalletService walletService) {
        this.walletService = walletService;
    }


    @PostMapping("/{userId}/reservations")
    public ResponseEntity<InternalWalletResponse> reserve(@PathVariable Long userId, @Valid @RequestBody WalletReservationRequest request) {
        return ResponseEntity.ok(walletService.reserveForMoneyMovement(userId, request));
    }

    @PostMapping("/{userId}/reservations/{reference}/complete")
    public ResponseEntity<Void> complete(@PathVariable Long userId, @PathVariable String reference) {
        walletService.completeReservationForMoneyMovement(userId, reference);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{userId}/reservations/{reference}")
    public ResponseEntity<Void> release(@PathVariable Long userId, @PathVariable String reference) {
        walletService.releaseReservationForMoneyMovement(userId, reference);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/transfers")
    public ResponseEntity<InternalWalletTransferResponse> transfer(
        @Valid @RequestBody InternalWalletTransferRequest request
    ) {
        return ResponseEntity.ok(walletService.transferForMoneyMovement(request));
    }
}
