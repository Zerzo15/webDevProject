package com.example.webApplication.Exception;

import java.sql.Timestamp;
import java.time.LocalDateTime;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Loi rieng cua dat hang, tach khoi GlobalExceptionHandler de khong dung file chung. */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CheckoutExceptionHandler {

    @ExceptionHandler(InvalidCheckoutException.class)
    public ResponseEntity<ErrorResponse> handleInvalidCheckout(InvalidCheckoutException ex) {
        return response(HttpStatus.BAD_REQUEST, "Invalid checkout", ex.getMessage());
    }

    @ExceptionHandler(PriceChangedException.class)
    public ResponseEntity<ErrorResponse> handlePriceChanged(PriceChangedException ex) {
        return response(HttpStatus.CONFLICT, "Price changed", ex.getMessage());
    }

    private ResponseEntity<ErrorResponse> response(HttpStatus status, String error, String message) {
        ErrorResponse body = new ErrorResponse(
            Timestamp.valueOf(LocalDateTime.now()), String.valueOf(status.value()), error, message);
        return new ResponseEntity<>(body, status);
    }
}
