package com.example.money_movement_service.modules.transfer;

import com.example.money_movement_service.common.response.ApiResponse;
import com.example.money_movement_service.messaging.producer.ProducerService;
import com.example.money_movement_service.modules.transfer.dto.request.CreateTransferRequest;
import com.example.money_movement_service.modules.transfer.dto.response.TransferResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;



@RestController
@RequestMapping("/api/v1/transfers")
@SecurityRequirement(name = "bearerAuth")
public class TransferController {

    private final TransferService transferService;
    private final ProducerService producerService;

    public TransferController(TransferService transferService, ProducerService producerService) {
        this.transferService = transferService;
        this.producerService = producerService;
    }


    @PostMapping("/test-event")
    public ResponseEntity<ApiResponse<String>> testEvent() {
        System.out.println("Publishing test event to RabbitMQ in api...");
        producerService.publishTransferCreatedEvent();

        return ResponseEntity.status(HttpStatus.ACCEPTED).body(
            ApiResponse.success(
                HttpStatus.ACCEPTED.value(),
                "Test event published",
                "Transfer-created test event sent to RabbitMQ"
            )
        );
    }

    @PostMapping
    public ResponseEntity<ApiResponse<TransferResponse>> createTransfer(@Valid @RequestBody CreateTransferRequest request) {
        //create a transfer and return the completed transfer response
        TransferResponse transfer = transferService.createTransfer(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(
            ApiResponse.success(HttpStatus.CREATED.value(), "Transfer created", transfer)
        );
    }

    @GetMapping("/{reference}")
    public ResponseEntity<ApiResponse<TransferResponse>> getTransfer(@PathVariable String reference) {
        //retrieve a transfer by its unique reference
        TransferResponse transfer = transferService.getTransfer(reference);
        return ResponseEntity.ok(
            ApiResponse.success(HttpStatus.OK.value(), "Transfer retrieved", transfer)
        );
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Page<TransferResponse>>> getTransferHistory(@PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        //retrieve the authenticated user's transfers with newest-first default ordering
        Page<TransferResponse> transfers = transferService.getTransferHistory(pageable);
        return ResponseEntity.ok(
            ApiResponse.success(HttpStatus.OK.value(), "Transfer history retrieved", transfers)
        );
    }
}
