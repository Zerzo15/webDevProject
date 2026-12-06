package com.example.webApplication.Dto;

import java.time.Instant;
import java.util.Locale;

import com.example.webApplication.Entity.AccountStatus;
import com.example.webApplication.Entity.UserRoleStatus;

public record AdminUserFilter(
    String keyword,
    UserRoleStatus role,
    AccountStatus accountStatus,
    Boolean emailVerified,
    Instant createdFrom,
    Instant createdTo,
    boolean deletedOnly
) {
    public String normalizedKeyword() {
        return keyword == null || keyword.isBlank()
            ? null
            : keyword.trim().toLowerCase(Locale.ROOT);
    }
}
