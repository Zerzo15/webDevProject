package com.example.webApplication.Dto;

import java.math.BigDecimal;
import java.time.Instant;

import com.example.webApplication.Entity.Voucher;
import com.example.webApplication.Entity.VoucherType;

public record VoucherResponse(
    long id,
    String code,
    VoucherType type,
    BigDecimal discountValue,
    BigDecimal maxDiscountAmount,
    BigDecimal minOrderAmount,
    Instant startDate,
    Instant endDate,
    int usageLimit,
    /** So phieu khach da nhan; lon hon 0 thi giao dien khong cho sua. */
    int claimedCount,
    int usedCount,
    /** true khi da co nguoi dung: giao dien hien nhan "Da dung". */
    boolean used,
    boolean active,
    Instant createdAt,
    String createdBy,
    Instant updatedAt,
    String updatedBy,
    Instant deletedAt
) {
    public static VoucherResponse from(Voucher voucher) {
        return new VoucherResponse(
            voucher.getId(), voucher.getCode(), voucher.getType(),
            voucher.getDiscountValue(), voucher.getMaxDiscountAmount(), voucher.getMinOrderAmount(),
            voucher.getStartDate(), voucher.getEndDate(),
            voucher.getUsageLimit(), voucher.getClaimedCount(),
            voucher.getUsedCount(), voucher.getUsedCount() > 0,
            voucher.isActive(),
            voucher.getCreatedAt(), voucher.getCreatedBy(),
            voucher.getUpdatedAt(), voucher.getUpdatedBy(), voucher.getDeletedAt());
    }
}
