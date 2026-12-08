package com.example.webApplication.Service.order;

import java.math.BigDecimal;

import com.example.webApplication.Entity.Voucher;

/** Cac khoan tien cua mot don. voucher = null khi khong dung ma. */
public record OrderPricing(
    BigDecimal subtotal,
    BigDecimal shippingFee,
    Voucher voucher,
    BigDecimal discountAmount,
    BigDecimal shippingDiscount
) {
    public BigDecimal total() {
        return subtotal.subtract(discountAmount).add(shippingFee).subtract(shippingDiscount);
    }
}
