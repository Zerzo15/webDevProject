package com.example.webApplication.Dto;

import java.sql.Timestamp;
import java.util.Map;

/** Catalog error body: shared shape plus field -> message for form mapping. */
public record CatalogErrorResponse(
    Timestamp timestamp,
    String status,
    String error,
    String message,
    Map<String, String> errors
) {
}
