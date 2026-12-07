package com.example.webApplication.Exception;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Map;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;

import com.example.webApplication.Dto.CatalogErrorResponse;

/**
 * Catalog-only error handling, kept separate so the shared
 * GlobalExceptionHandler does not have to change.
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CatalogExceptionHandler {

    @ExceptionHandler(InvalidCatalogRequestException.class)
    public ResponseEntity<CatalogErrorResponse> handleInvalidRequest(InvalidCatalogRequestException ex) {
        return ResponseEntity.badRequest().body(new CatalogErrorResponse(
            Timestamp.valueOf(LocalDateTime.now()),
            String.valueOf(HttpStatus.BAD_REQUEST.value()),
            "Invalid catalog request",
            ex.getMessage(),
            ex.getErrors()
        ));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<CatalogErrorResponse> handleUploadTooLarge(MaxUploadSizeExceededException ex) {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(new CatalogErrorResponse(
            Timestamp.valueOf(LocalDateTime.now()),
            String.valueOf(HttpStatus.PAYLOAD_TOO_LARGE.value()),
            "Upload too large",
            "Image must be at most 2 MB",
            Map.of("file", "Image must be at most 2 MB")
        ));
    }

    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<CatalogErrorResponse> handleMultipart(MultipartException ex) {
        return ResponseEntity.badRequest().body(new CatalogErrorResponse(
            Timestamp.valueOf(LocalDateTime.now()),
            String.valueOf(HttpStatus.BAD_REQUEST.value()),
            "Invalid upload",
            "The uploaded file could not be read",
            Map.of("file", "The uploaded file could not be read")
        ));
    }

    @ExceptionHandler(CatalogConflictException.class)
    public ResponseEntity<CatalogErrorResponse> handleConflict(CatalogConflictException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new CatalogErrorResponse(
            Timestamp.valueOf(LocalDateTime.now()),
            String.valueOf(HttpStatus.CONFLICT.value()),
            "Catalog conflict",
            ex.getMessage(),
            Map.of()
        ));
    }
}
