package com.example.webApplication.Exception;

/** Tong tien hoac danh sach mon trong gio da doi sau khi xem truoc: chua tao don (409). */
public class PriceChangedException extends RuntimeException {
    public PriceChangedException() {
        super("PRICE_CHANGED");
    }

    public PriceChangedException(String code) {
        super(code);
    }
}
