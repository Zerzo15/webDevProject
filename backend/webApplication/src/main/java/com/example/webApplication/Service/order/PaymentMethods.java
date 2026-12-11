package com.example.webApplication.Service.order;

import com.example.webApplication.Exception.InvalidCheckoutException;

/** Cac cach thanh toan don hang. */
public final class PaymentMethods {

    public static final String COD = "COD";
    public static final String BANK_TRANSFER = "BANK_TRANSFER";
    public static final String UNPAID = "UNPAID";
    public static final String PAID = "PAID";

    private PaymentMethods() {
    }

    /** Bo trong thi la COD; gia tri la bao loi 400. */
    public static String normalize(String value) {
        if (value == null || value.isBlank()) {
            return COD;
        }
        String method = value.trim().toUpperCase();
        if (!COD.equals(method) && !BANK_TRANSFER.equals(method)) {
            throw new InvalidCheckoutException("paymentMethod must be COD or BANK_TRANSFER");
        }
        return method;
    }
}
