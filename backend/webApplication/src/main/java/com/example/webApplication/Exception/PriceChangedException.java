package com.example.webApplication.Exception;

/** Tong tien khach dang nhin khac tong server vua tinh: chua tao don (409). */
public class PriceChangedException extends RuntimeException {
    public PriceChangedException() {
        super("PRICE_CHANGED");
    }
}
