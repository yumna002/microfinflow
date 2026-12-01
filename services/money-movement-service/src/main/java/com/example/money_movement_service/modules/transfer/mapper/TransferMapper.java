package com.example.money_movement_service.modules.transfer.mapper;

import com.example.money_movement_service.modules.transfer.dto.response.TransferResponse;
import com.example.money_movement_service.modules.transfer.entity.Transfer;
import org.springframework.stereotype.Component;



@Component
public class TransferMapper {

    //map participant IDs and transfer details into the response shape
    public TransferResponse toResponse(Transfer transfer) {
        return new TransferResponse(
            transfer.getReference(),
            transfer.getSenderUserId(),
            transfer.getReceiverUserId(),
            transfer.getAmount(),
            transfer.getCurrency(),
            transfer.getTransferStatus(),
            transfer.getCreatedAt(),
            transfer.getUpdatedAt()
        );
    }
}
