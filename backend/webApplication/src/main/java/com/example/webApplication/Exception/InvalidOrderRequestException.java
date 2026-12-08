package com.example.webApplication.Exception;

/** Yeu cau xu ly don thieu hoac sai thong tin (400). */
public class InvalidOrderRequestException extends RuntimeException {
    public InvalidOrderRequestException(String message) {
        super(message);
    }
}
