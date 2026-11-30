package com.example.identity_service.modules.auth.security;

import com.example.identity_service.modules.auth.enums.RoleEnum;



public record AuthPrincipal(
    Long userId,
    Long sessionId,
    String jti,
    int tokenVersion,
    RoleEnum role
) {
}
