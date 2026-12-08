package com.example.webApplication.Exception;

/** Thong tin dat hang hoac huy don thieu, sai (400). */
public class InvalidCheckoutException extends RuntimeException {
    public InvalidCheckoutException(String message) {
        super(message);
    }
}
