package com.example.webApplication.Exception;

import java.util.Map;

/** Invalid catalog payload; maps a request field to a message. */
public class InvalidCatalogRequestException extends RuntimeException {

    private final Map<String, String> errors;

    public InvalidCatalogRequestException(String message) {
        this(message, Map.of());
    }

    public InvalidCatalogRequestException(String message, Map<String, String> errors) {
        super(message);
        this.errors = errors == null ? Map.of() : Map.copyOf(errors);
    }

    public Map<String, String> getErrors() {
        return errors;
    }
}
