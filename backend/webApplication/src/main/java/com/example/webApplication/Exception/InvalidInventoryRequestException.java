package com.example.webApplication.Exception;

public class InvalidInventoryRequestException extends RuntimeException {

    public InvalidInventoryRequestException(String message) {
        super(message);
    }
}
