package com.example.webApplication.Exception;

public class InvalidCartRequestException extends RuntimeException {
    public InvalidCartRequestException(String message) {
        super(message);
    }
}
