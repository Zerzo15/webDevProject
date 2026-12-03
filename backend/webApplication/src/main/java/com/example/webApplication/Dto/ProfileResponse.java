package com.example.webApplication.Dto;

import java.time.Instant;

import com.example.webApplication.Entity.AccountStatus;
import com.example.webApplication.Entity.UserRoleStatus;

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
