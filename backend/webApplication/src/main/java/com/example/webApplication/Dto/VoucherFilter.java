package com.example.webApplication.Dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Locale;

import com.example.webApplication.Entity.VoucherType;

/**
 * 5 bo loc: ma, loai, hoat dong, khoang hieu luc, khoang don toi thieu.
 * validFrom giu voucher co endDate >= validFrom; validTo giu voucher co startDate <= validTo.
 */
public record VoucherFilter(
    String code,
    VoucherType type,
    Boolean active,
    Instant validFrom,
    Instant validTo,
    BigDecimal minOrderFrom,
    BigDecimal minOrderTo,
    boolean deletedOnly
) {
    public String normalizedCode() {
        return code == null || code.isBlank() ? null : code.trim().toLowerCase(Locale.ROOT);
    }
}
