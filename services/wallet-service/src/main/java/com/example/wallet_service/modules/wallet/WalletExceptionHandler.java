package com.example.wallet_service.modules.wallet;

import com.example.wallet_service.common.response.ApiResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;



@RestControllerAdvice
public class WalletExceptionHandler {

    @ExceptionHandler(WalletException.class)
    public ResponseEntity<ApiResponse<Void>> handleWalletException(WalletException exception) {
        return ResponseEntity
            .status(exception.getStatus())
            .body(new ApiResponse<>(
                exception.getStatus().value(),
                exception.getMessage(),
                null
            ));
    }
}
