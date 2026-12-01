package com.example.money_movement_service.modules.transfer.repository;

import com.example.money_movement_service.modules.transfer.entity.Transfer;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;



public interface TransferRepository extends JpaRepository<Transfer, Long> {

    //find one transfer by its public reference
    Optional<Transfer> findByReference(String reference);

    //find transfers where the authenticated user is either participant
    @Query("""
        select transfer
        from Transfer transfer
        where transfer.senderUserId = :userId
            or transfer.receiverUserId = :userId
        """)
    Page<Transfer> findAllInvolvingUser(@Param("userId") Long userId, Pageable pageable);
}
