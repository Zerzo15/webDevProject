package com.example.webApplication.Exception;

import java.sql.Timestamp;
import java.time.LocalDateTime;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Loi rieng cua voucher, tach khoi GlobalExceptionHandler de khong dung file chung.
 * Order cao nhat de chay truoc handler Exception chung (neu khong se thanh 500).
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class VoucherExceptionHandler {

    @ExceptionHandler(InvalidVoucherException.class)
    public ResponseEntity<ErrorResponse> handleInvalidVoucher(InvalidVoucherException ex) {
        return response(HttpStatus.BAD_REQUEST, "Invalid voucher", ex.getMessage());
    }

    @ExceptionHandler(VoucherConflictException.class)
    public ResponseEntity<ErrorResponse> handleVoucherConflict(VoucherConflictException ex) {
        return response(HttpStatus.CONFLICT, "Voucher conflict", ex.getMessage());
    }

    /** message la ma ly do (VD: VOUCHER_EXPIRED) de giao dien tu dich. */
    @ExceptionHandler(VoucherNotApplicableException.class)
    public ResponseEntity<ErrorResponse> handleVoucherNotApplicable(VoucherNotApplicableException ex) {
        return response(HttpStatus.CONFLICT, "Voucher not applicable", ex.getMessage());
    }

    private ResponseEntity<ErrorResponse> response(HttpStatus status, String error, String message) {
        ErrorResponse body = new ErrorResponse(
            Timestamp.valueOf(LocalDateTime.now()), String.valueOf(status.value()), error, message);
        return new ResponseEntity<>(body, status);
    }
}
