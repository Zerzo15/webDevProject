package com.example.webApplication.Exception;

/** A catalog operation conflicts with current data (duplicate slug, attached products). */
public class CatalogConflictException extends RuntimeException {
    public CatalogConflictException(String message) {
        super(message);
    }
}
