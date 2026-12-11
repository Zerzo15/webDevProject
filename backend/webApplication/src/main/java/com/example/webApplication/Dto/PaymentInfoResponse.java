package com.example.webApplication.Dto;

import java.math.BigDecimal;
import java.time.Instant;

/** Thong tin de khach chuyen khoan cho mot don: so tien, noi dung va chuoi cua ma QR. */
public record PaymentInfoResponse(
    long orderId,
    String paymentMethod,
    String paymentStatus,
    Instant paidAt,
    BigDecimal amount,
    String bankName,
    String accountNo,
    String accountName,
    String transferContent,
    String qrPayload
) {
}
