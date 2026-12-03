package com.example.webApplication.Dto;

public record ChangePasswordRequest(
    String currentPassword,
    String newPassword,
    String confirmNewPassword
) {
}
