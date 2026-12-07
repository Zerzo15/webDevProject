package com.example.webApplication.Dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Locale;

/**
 * Catalog filters (FR-3.2): keyword across several fields, category, price
 * range, tag, availability, active flag, size, color and creation date range.
 */
public record ProductFilter(
    String keyword,
    Long categoryId,
    BigDecimal minPrice,
    BigDecimal maxPrice,
    Long tagId,
    Boolean inStock,
    Boolean active,
    String size,
    String color,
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
