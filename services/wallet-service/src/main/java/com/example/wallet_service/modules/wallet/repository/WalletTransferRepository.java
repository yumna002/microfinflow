package com.example.wallet_service.modules.wallet.repository;

import com.example.wallet_service.modules.wallet.entity.WalletTransfer;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;



public interface WalletTransferRepository extends JpaRepository<WalletTransfer, Long> {
    Optional<WalletTransfer> findByReference(String reference);
}
