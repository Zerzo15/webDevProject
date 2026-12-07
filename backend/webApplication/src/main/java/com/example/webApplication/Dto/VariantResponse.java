package com.example.webApplication.Dto;

public record VariantResponse(
    Long id,
    String size,
    String color,
    int stockQuantity
) {
}
