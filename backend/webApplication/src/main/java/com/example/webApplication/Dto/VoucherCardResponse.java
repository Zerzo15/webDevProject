package com.example.webApplication.Dto;

import java.math.BigDecimal;
import java.time.Instant;

import com.example.webApplication.Entity.Voucher;
import com.example.webApplication.Entity.VoucherType;

/** Voucher nhu khach nhin thay: khong co so lieu va ten nguoi tao cua Admin. */
public record VoucherCardResponse(
    long id,
    String code,
    VoucherType type,
    BigDecimal discountValue,
    BigDecimal maxDiscountAmount,
    BigDecimal minOrderAmount,
    Instant startDate,
    Instant endDate,
    /** false khi voucher bi tat, chua toi ngay hoac da het han. */
    boolean usable,
    /** true thi nut "Nhan" doi thanh "Da nhan" va mo di. */
    boolean claimed
) {
    public static VoucherCardResponse from(Voucher voucher, Instant now, boolean claimed) {
        boolean usable = voucher.isActive()
            && !now.isBefore(voucher.getStartDate())
            && !now.isAfter(voucher.getEndDate());
        return new VoucherCardResponse(
            voucher.getId(), voucher.getCode(), voucher.getType(),
            voucher.getDiscountValue(), voucher.getMaxDiscountAmount(), voucher.getMinOrderAmount(),
            voucher.getStartDate(), voucher.getEndDate(), usable, claimed);
    }
}
