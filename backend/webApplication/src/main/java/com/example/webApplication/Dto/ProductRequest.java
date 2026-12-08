package com.example.webApplication.Dto;

import java.math.BigDecimal;
import java.util.List;

/** Create/update payload with nested variants and tag ids. */
public record ProductRequest(
    String name,
    String slug,
    String description,
    String brand,
    String material,
    BigDecimal basePrice,
    Integer weightGrams,
    Long categoryId,
    Boolean active,
    List<VariantRequest> variants,
    List<Long> tagIds
) {
}
