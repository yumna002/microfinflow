package com.example.money_movement_service.modules.transaction;

import com.example.money_movement_service.modules.transaction.dto.request.DepositRequest;
import com.example.money_movement_service.modules.transaction.dto.request.WithdrawalRequest;
import com.example.money_movement_service.modules.transaction.dto.response.TransactionResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface TransactionService {

    TransactionResponse deposit(DepositRequest request);

    TransactionResponse withdraw(WithdrawalRequest request);

    TransactionResponse getTransaction(String reference);

    Page<TransactionResponse> getMyTransactions(Pageable pageable);
}
