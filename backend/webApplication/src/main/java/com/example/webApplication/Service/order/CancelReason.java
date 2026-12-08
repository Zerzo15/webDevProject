package com.example.webApplication.Service.order;

import java.util.Arrays;
import java.util.List;

import com.example.webApplication.Exception.InvalidOrderRequestException;

/**
 * Ly do huy chon tu danh sach. Ma cua khach va cua shop khong trung nhau, nen nhin lich su
 * la biet ai khoi xuong viec hoan hang. Giao dien tu dich ma sang tieng Viet.
 */
public enum CancelReason {
    CHANGE_ADDRESS_OR_PHONE(false),
    CHANGE_PRODUCT_OR_SIZE(false),
    VOUCHER_PROBLEM(false),
    FOUND_BETTER_PRICE(false),
    CHANGED_MIND(false),
    OTHER(false),

    OUT_OF_STOCK(true),
    CUSTOMER_REQUESTED(true),
    UNREACHABLE(true),
    DELIVERY_REFUSED(true),
    SUSPECTED_FRAUD_OR_DUPLICATE(true),
    SHOP_OTHER(true);

    private static final int MAX_NOTE = 200;

    private final boolean forShop;

    CancelReason(boolean forShop) {
        this.forShop = forShop;
    }

    public static List<String> codes(boolean forShop) {
        return Arrays.stream(values()).filter(r -> r.forShop == forShop).map(Enum::name).toList();
    }

    /** Kiem tra va ghep thanh chuoi luu vao lich su: "MA" hoac "MA: ghi chu". */
    static String format(String code, String note, boolean forShop) {
        if (code == null || !codes(forShop).contains(code)) {
            throw new InvalidOrderRequestException("reasonCode must be one of " + codes(forShop));
        }
        String text = note == null ? "" : note.trim();
        if (text.length() > MAX_NOTE) {
            throw new InvalidOrderRequestException("note must be at most " + MAX_NOTE + " characters");
        }
        if (text.isEmpty() && (code.equals(OTHER.name()) || code.equals(SHOP_OTHER.name()))) {
            throw new InvalidOrderRequestException("note is required for " + code);
        }
        return text.isEmpty() ? code : code + ": " + text;
    }

    /** Dong lich su nay co phai do shop ghi khong. */
    static boolean isFromShop(String storedReason) {
        return storedReason != null && codes(true).contains(storedReason.split(":", 2)[0]);
    }
}
