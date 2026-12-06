package com.example.webApplication.Dto;

import com.example.webApplication.Entity.UserRoleStatus;

public record AdminUserCreateRequest(
    String email,
    String phone,
    String fullName,
    String password,
    UserRoleStatus role
) {
}
