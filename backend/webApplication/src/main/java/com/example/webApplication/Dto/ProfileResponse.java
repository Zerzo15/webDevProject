package com.example.webApplication.Dto;

import java.time.Instant;

import com.example.webApplication.Entity.AccountStatus;
import com.example.webApplication.Entity.UserRoleStatus;

/**
 * Public profile representation. Never add password or refresh-token fields.
 */
public record ProfileResponse(
    Long id,
    String email,
    String phone,
    String fullName,
    UserRoleStatus role,
    AccountStatus accountStatus,
    boolean emailVerified,
    Instant createdAt
) {
}
