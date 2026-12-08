package com.example.webApplication.Exception;

public class ProductUnavailableException extends RuntimeException {
    public ProductUnavailableException(long variantId) {
        super("Product variant " + variantId + " is no longer sold");
    }
}
