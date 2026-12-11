package com.example.webApplication.Dto;

import java.math.BigDecimal;
import java.time.Instant;

import com.example.webApplication.Entity.OrderStatus;

/** Mot dong trong danh sach don cua Staff/Admin. */
public record AdminOrderSummaryResponse(
    long id,
    OrderStatus status,
    Instant createdAt,
    String customerEmail,
    String recipientName,
    BigDecimal total,
    String paymentMethod,
    String paymentStatus,
    long itemCount
) {
}
