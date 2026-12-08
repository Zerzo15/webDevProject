package com.example.webApplication.Dto;

public record ProductImageResponse(
    Long id,
    Long productId,
    String imageUrl,
    String originalFilename,
    String contentType,
    long sizeBytes,
    boolean primary,
    int displayOrder
) {
}
