package com.example.webApplication.Dto;

import com.example.webApplication.Entity.AccountStatus;
import com.example.webApplication.Entity.UserRoleStatus;

public record AdminUserUpdateRequest(
    UserRoleStatus role,
    AccountStatus accountStatus
) {
}
