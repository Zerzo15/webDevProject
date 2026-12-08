package com.example.webApplication.Dto;

import java.math.BigDecimal;
import java.time.Instant;

import com.example.webApplication.Entity.OrderStatus;

/** Mot dong trong danh sach "Don cua toi". */
public record OrderSummaryResponse(long id, OrderStatus status, Instant createdAt,
                                   BigDecimal total, long itemCount) {
}
