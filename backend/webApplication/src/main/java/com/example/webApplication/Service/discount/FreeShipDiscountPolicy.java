package com.example.webApplication.Service.discount;

import java.math.BigDecimal;

import org.springframework.stereotype.Component;

import com.example.webApplication.Entity.Voucher;
import com.example.webApplication.Entity.VoucherType;

/** Mien toan bo phi ship. Khong dung discountValue. */
@Component
public class FreeShipDiscountPolicy implements DiscountPolicy {

    @Override
    public VoucherType type() {
        return VoucherType.FREESHIP;
    }

    @Override
    public DiscountResult calculate(Voucher voucher, BigDecimal subtotal, BigDecimal shippingFee) {
        return DiscountResult.onShipping(shippingFee);
    }
}
