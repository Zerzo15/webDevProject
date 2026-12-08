package com.example.webApplication.Dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record ProductResponse(
    Long id,
    String name,
    String slug,
    String description,
    String brand,
    String material,
    BigDecimal basePrice,
    int weightGrams,
    Long categoryId,
    String categoryName,
    boolean active,
    List<VariantResponse> variants,
    List<TagResponse> tags,
    String primaryImageUrl,
    Instant createdAt,
    String createdBy,
    Instant updatedAt,
    String updatedBy,
    Instant deletedAt,
    String deletedBy
) {
}
