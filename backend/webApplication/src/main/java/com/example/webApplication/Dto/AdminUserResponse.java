package com.example.webApplication.Dto;

import java.time.Instant;

import com.example.webApplication.Entity.AccountStatus;
import com.example.webApplication.Entity.UserRoleStatus;

public record AdminUserResponse(
    Long id,
    String email,
    String phone,
    String fullName,
    UserRoleStatus role,
    AccountStatus accountStatus,
    boolean emailVerified,
    Instant createdAt,
    Instant updatedAt,
    String createdBy,
    String updatedBy,
    Instant deletedAt,
    String deletedBy
) {
}
