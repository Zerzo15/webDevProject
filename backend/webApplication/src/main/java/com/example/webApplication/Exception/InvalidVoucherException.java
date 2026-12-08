package com.example.webApplication.Exception;

/** Du lieu voucher khong hop le (400). */
public class InvalidVoucherException extends RuntimeException {
    public InvalidVoucherException(String message) {
        super(message);
    }
}
