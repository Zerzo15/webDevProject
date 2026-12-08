package com.example.webApplication.Dto;

/** A variant in a product payload; id is null for a newly created variant. */
public record VariantRequest(
    Long id,
    String size,
    String color,
    Integer stockQuantity
) {
}
