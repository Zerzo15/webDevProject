package com.example.webApplication.Exception;

public class InsufficientStockException extends RuntimeException {
    public InsufficientStockException(long variantId, int requested) {
        super("Not enough stock for product variant " + variantId + " (requested " + requested + ")");
    }
}
