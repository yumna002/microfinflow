package com.example.money_movement_service.modules.transaction.repository;

import com.example.money_movement_service.modules.transaction.entity.Transaction;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {
    Optional<Transaction> findByUserIdAndIdempotencyKey(Long userId, String idempotencyKey);

    Optional<Transaction> findByReferenceAndUserId(String reference, Long userId);

    Page<Transaction> findAllByUserId(Long userId, Pageable pageable);
}
