package com.example.webApplication.Dto;

import java.time.Instant;

/** Category as returned by the API; the parent is flattened to id and name. */
public record CategoryResponse(
    Long id,
    String name,
    String slug,
    String description,
    Long parentId,
    String parentName,
    int displayOrder,
    boolean active,
    Instant createdAt,
    String createdBy,
    Instant updatedAt,
    String updatedBy,
    Instant deletedAt,
    String deletedBy
) {
}
