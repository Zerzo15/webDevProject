package com.example.webApplication.Dto;

import java.math.BigDecimal;
import java.time.Instant;

import com.example.webApplication.Entity.OrderStatus;

/** Bo loc danh sach don cua Staff/Admin; truong null thi bo qua. */
public record AdminOrderFilter(
    OrderStatus status,
    Instant from,
    Instant to,
    BigDecimal minTotal,
    BigDecimal maxTotal,
    String paymentMethod,
    String keyword
) {
}
