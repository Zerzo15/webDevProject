package com.example.webApplication.Dto;

/** Create/update payload; validation happens in CategoryService. */
public record CategoryRequest(
    String name,
    String slug,
    String description,
    Long parentId,
    Integer displayOrder,
    Boolean active
) {
}
