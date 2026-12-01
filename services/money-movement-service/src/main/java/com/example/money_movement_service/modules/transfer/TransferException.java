package com.example.money_movement_service.modules.transfer;

import org.springframework.http.HttpStatus;



//represent an expected transfer operation error with its HTTP status
public class TransferException extends RuntimeException {

    private final HttpStatus status;


    public TransferException(HttpStatus status, String message) {
        //create a transfer error for API response handling
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        //return the HTTP status associated with this transfer error
        return status;
    }
}
