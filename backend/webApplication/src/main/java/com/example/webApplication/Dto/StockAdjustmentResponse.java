package com.example.webApplication.Dto;

import java.time.Instant;

import com.example.webApplication.Entity.InventoryAdjustment;

public record StockAdjustmentResponse(
    long id,
    long variantId,
    int delta,
    int quantityAfter,
    String reason,
    String createdBy,
    Instant createdAt
) {
    public static StockAdjustmentResponse from(InventoryAdjustment a) {
        return new StockAdjustmentResponse(a.getId(), a.getProductVariantId(), a.getDelta(),
            a.getQuantityAfter(), a.getReason(), a.getCreatedBy(), a.getCreatedAt());
    }
}
