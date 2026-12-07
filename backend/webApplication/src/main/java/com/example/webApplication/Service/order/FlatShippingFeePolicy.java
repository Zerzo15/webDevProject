package com.example.webApplication.Service.order;

import java.math.BigDecimal;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Mot muc phi cho moi don. Chi voucher FREESHIP moi mien duoc. */
@Component
public class FlatShippingFeePolicy implements ShippingFeePolicy {

    private final BigDecimal flatFee;

    public FlatShippingFeePolicy(@Value("${shop.shipping.flat-fee:30000}") BigDecimal flatFee) {
        this.flatFee = flatFee;
    }

    @Override
    public BigDecimal feeFor(BigDecimal subtotal) {
        return flatFee;
    }
}
