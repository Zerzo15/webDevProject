package com.example.webApplication.Dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.example.webApplication.Entity.OrderStatus;
import com.fasterxml.jackson.annotation.JsonInclude;

/** Chi tiet mot don. changedBy chi co o API quan tri, de khong lo email nhan vien cho khach. */
public record OrderResponse(
    long id,
    OrderStatus status,
    Instant createdAt,
    String recipientName,
    String recipientPhone,
    String address,
    String note,
    String paymentMethod,
    String paymentStatus,
    Instant paidAt,
    String trackingCode,
    List<Line> items,
    BigDecimal subtotal,
    BigDecimal shippingFee,
    String voucherCode,
    BigDecimal discountAmount,
    BigDecimal shippingDiscount,
    BigDecimal total,
    List<Step> history
) {
    public record Line(long variantId, String productName, String size, String color,
                       BigDecimal unitPrice, int quantity, BigDecimal lineTotal) {
    }

    public record Step(OrderStatus from, OrderStatus to, Instant changedAt, String reason,
                       @JsonInclude(JsonInclude.Include.NON_NULL) String changedBy) {
    }
}
