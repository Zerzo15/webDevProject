package com.example.webApplication.Dto;

import java.math.BigDecimal;
import java.util.List;

import com.example.webApplication.Service.order.OrderPricing;

/** total = subtotal - discountAmount + shippingFee - shippingDiscount. */
public record CheckoutPreviewResponse(
    List<Line> items,
    BigDecimal subtotal,
    BigDecimal shippingFee,
    Long voucherId,
    String voucherCode,
    BigDecimal discountAmount,
    BigDecimal shippingDiscount,
    BigDecimal total,
    String cartFingerprint
) {
    public record Line(long variantId, String productName, String size, String color,
                       BigDecimal unitPrice, int quantity, BigDecimal lineTotal) {
    }

    public static CheckoutPreviewResponse from(List<CartItemResponse> items, OrderPricing pricing,
                                               String cartFingerprint) {
        List<Line> lines = items.stream()
            .map(item -> new Line(item.variantId(), item.productName(), item.size(), item.color(),
                item.unitPrice(), item.quantity(), item.lineTotal()))
            .toList();
        return new CheckoutPreviewResponse(
            lines, pricing.subtotal(), pricing.shippingFee(),
            pricing.voucher() == null ? null : pricing.voucher().getId(),
            pricing.voucher() == null ? null : pricing.voucher().getCode(),
            pricing.discountAmount(), pricing.shippingDiscount(), pricing.total(),
            cartFingerprint);
    }
}
