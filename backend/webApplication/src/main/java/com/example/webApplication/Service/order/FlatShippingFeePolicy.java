package com.example.webApplication.Service.order;

import java.math.BigDecimal;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Phi ship co dinh, mien phi khi gia tri don dat nguong freeThreshold. */
@Component
public class FlatShippingFeePolicy implements ShippingFeePolicy {

    private final BigDecimal flatFee;
    private final BigDecimal freeThreshold;

    @Autowired
    public FlatShippingFeePolicy(
            @Value("${shop.shipping.flat-fee:30000}") BigDecimal flatFee,
            @Value("${shop.shipping.free-threshold:500000}") BigDecimal freeThreshold) {
        this.flatFee = flatFee;
        this.freeThreshold = freeThreshold;
    }

    public FlatShippingFeePolicy(BigDecimal flatFee) {
        this(flatFee, new BigDecimal("500000"));
    }

    public BigDecimal flatFee() {
        return flatFee;
    }

    public BigDecimal freeThreshold() {
        return freeThreshold;
    }

    @Override
    public BigDecimal feeFor(BigDecimal orderValue) {
        if (freeThreshold != null && freeThreshold.compareTo(BigDecimal.ZERO) > 0
                && orderValue != null && orderValue.compareTo(freeThreshold) >= 0) {
            return BigDecimal.ZERO;
        }
        return flatFee;
    }
}
