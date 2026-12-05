package com.example.webApplication.Dto;

import java.math.BigDecimal;

/**
 * maxQuantity va canIncrease danh cho nut + tren giao dien:
 * canIncrease = false thi lam mo nut.
 */
public record CartItemResponse(
    long id,
    long variantId,
    long productId,
    String productName,
    String size,
    String color,
    BigDecimal unitPrice,
    int quantity,
    BigDecimal lineTotal,
    int maxQuantity,
    boolean canIncrease,
    CartItemStatus status
) {
}
