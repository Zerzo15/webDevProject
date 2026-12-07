package com.example.webApplication.Dto;

import java.time.Instant;
import java.util.Locale;

/** Five filters (FR-3.2) plus the trash flag. */
public record CategoryFilter(
    String keyword,
    Long parentId,
    Boolean active,
    Boolean hasProducts,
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
