package com.example.webApplication.Dto;

public record UpdateProfileRequest(
    String fullName,
    String phone
) {
}
