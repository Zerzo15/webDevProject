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

    /** Tách từ khóa theo dấu gạch ngang, gạch dưới hoặc khoảng trắng để tìm cả "dry fit" lẫn "Dry-Fit". */
    public String[] keywordTokens() {
        if (keyword == null || keyword.isBlank()) {
            return new String[0];
        }
        String collapsed = keyword.trim().toLowerCase(Locale.ROOT).replaceAll("[-_\\s]+", " ").trim();
        return collapsed.isEmpty() ? new String[0] : collapsed.split(" ");
    }
}
