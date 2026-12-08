package com.example.webApplication.Exception;

/** Thao tac voucher xung dot voi trang thai hien tai: trung ma, da dung, dang co don tham chieu (409). */
public class VoucherConflictException extends RuntimeException {
    public VoucherConflictException(String message) {
        super(message);
    }
}
