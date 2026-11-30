package com.example.identity_service.modules.auth.repository;

import com.example.identity_service.modules.auth.entity.BlockedAccessToken;
import org.springframework.data.jpa.repository.JpaRepository;



public interface BlockedAccessTokenRepository extends JpaRepository<BlockedAccessToken, Long> {
    boolean existsByJti(String jti);
}
