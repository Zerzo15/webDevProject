package com.example.webApplication.Dto;

import java.math.BigDecimal;
import java.time.Instant;

import com.example.webApplication.Entity.VoucherType;

/**
 * Du lieu tao/sua voucher. Khong co usedCount: client khong duoc dat so luot da dung.
 * Truong null thi dung mac dinh: minOrderAmount 0, usageLimit 100, active true.
 */
public record VoucherRequest(
    String code,
    VoucherType type,
    BigDecimal discountValue,
    BigDecimal maxDiscountAmount,
    BigDecimal minOrderAmount,
    Instant startDate,
    Instant endDate,
    Integer usageLimit,
    Boolean active
) {
}
