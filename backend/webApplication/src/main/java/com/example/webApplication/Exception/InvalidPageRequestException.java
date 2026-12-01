package com.example.webApplication.Exception;

/**
 * Controlled client-input error for invalid page or sort parameters.
 */
public class InvalidPageRequestException extends RuntimeException {
    public InvalidPageRequestException(String message) {
        super(message);
    }
}
