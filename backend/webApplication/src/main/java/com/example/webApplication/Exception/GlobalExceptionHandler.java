package com.example.webApplication.Exception;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;

import com.example.webApplication.Dto.CatalogErrorResponse;

@RestControllerAdvice 
public class GlobalExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleResourceNotFoundException(ResourceNotFoundException ex) {
        return createErrorResponse(HttpStatus.NOT_FOUND, "Resource not found", ex.getMessage());
    }

    @ExceptionHandler(InvalidRegistrationException.class)
    public ResponseEntity<ErrorResponse> handleInvalidRegistrationException(InvalidRegistrationException ex) {
        return createErrorResponse(HttpStatus.BAD_REQUEST, "Invalid registration", ex.getMessage());
    }

    @ExceptionHandler(InvalidPageRequestException.class)
    public ResponseEntity<ErrorResponse> handleInvalidPageRequestException(InvalidPageRequestException ex) {
        return createErrorResponse(HttpStatus.BAD_REQUEST, "Invalid page request", ex.getMessage());
    }

    @ExceptionHandler(InvalidProfileException.class)
    public ResponseEntity<ErrorResponse> handleInvalidProfileException(InvalidProfileException ex) {
        return createErrorResponse(HttpStatus.BAD_REQUEST, "Invalid profile", ex.getMessage());
    }

    @ExceptionHandler(InvalidPasswordChangeException.class)
    public ResponseEntity<ErrorResponse> handleInvalidPasswordChangeException(InvalidPasswordChangeException ex) {
        return createErrorResponse(HttpStatus.BAD_REQUEST, "Invalid password change", ex.getMessage());
    }

    @ExceptionHandler(UserAlreadyExistsException.class)
    public ResponseEntity<ErrorResponse> handleUserAlreadyExistsException(UserAlreadyExistsException ex) {
        return createErrorResponse(HttpStatus.CONFLICT, "User already exists", ex.getMessage());
    }

    @ExceptionHandler(UserAdminException.class)
    public ResponseEntity<ErrorResponse> handleUserAdminException(UserAdminException ex) {
        return createErrorResponse(HttpStatus.BAD_REQUEST, "Invalid user administration operation", ex.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleException(Exception ex) {
        return createErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred", ex.getMessage());
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ErrorResponse> handleBadCredentialsException(BadCredentialsException ex) {
        return createErrorResponse(HttpStatus.UNAUTHORIZED, "Invalid credentials", "Login ID or password is incorrect");
    }

    @ExceptionHandler(RefreshTokenException.class)
    public ResponseEntity<ErrorResponse> handleRefreshTokenException(Exception ex) {
        return createErrorResponse(HttpStatus.UNAUTHORIZED, "Refresh token expired", "Try login again");
    }

    @ExceptionHandler(OtpException.class) 
    public ResponseEntity<ErrorResponse> handleOtpException(Exception ex) {
        return createErrorResponse(HttpStatus.BAD_REQUEST, "Invalid OTP validation", ex.getMessage());
    }

    @ExceptionHandler(EmailNotVerifyException.class)
    public ResponseEntity<ErrorResponse> handleEmailNotVerifyException(Exception ex) {
        return createErrorResponse(HttpStatus.FORBIDDEN, "EMAIL_NOT_VERIFIED", ex.getMessage());
    }

    @ExceptionHandler(DisabledException.class)
    public ResponseEntity<ErrorResponse> handleDisabledException(Exception ex) {
        return createErrorResponse(HttpStatus.FORBIDDEN, "EMAIL_NOT_VERIFIED", "Verify your email");
    }

    @ExceptionHandler(EmailDeliveryException.class)
    public ResponseEntity<ErrorResponse> handleEmailDeliveryException(EmailDeliveryException ex) {
        return createErrorResponse(HttpStatus.SERVICE_UNAVAILABLE, "Email delivery failed", ex.getMessage());
    }

    @ExceptionHandler(InvalidOrderTransitionException.class)
    public ResponseEntity<ErrorResponse> handleInvalidTransition(InvalidOrderTransitionException ex) {
        return createErrorResponse(HttpStatus.CONFLICT, "Invalid order transition", ex.getMessage());
    }

    @ExceptionHandler(OrderTransitionForbiddenException.class)
    public ResponseEntity<ErrorResponse> handleForbidden(OrderTransitionForbiddenException ex) {
        return createErrorResponse(HttpStatus.FORBIDDEN, "Order transition not allowed", ex.getMessage());
    }

    @ExceptionHandler(InsufficientStockException.class)
    public ResponseEntity<ErrorResponse> handleInsufficientStock(InsufficientStockException ex) {
        return createErrorResponse(HttpStatus.CONFLICT, "Insufficient stock", ex.getMessage());
    }

    @ExceptionHandler(InvalidCartRequestException.class)
    public ResponseEntity<ErrorResponse> handleInvalidCartRequest(InvalidCartRequestException ex) {
        return createErrorResponse(HttpStatus.BAD_REQUEST, "Invalid cart request", ex.getMessage());
    }

    @ExceptionHandler(ProductUnavailableException.class)
    public ResponseEntity<ErrorResponse> handleProductUnavailable(ProductUnavailableException ex) {
        return createErrorResponse(HttpStatus.CONFLICT, "Product unavailable", ex.getMessage());
    }

    // Neu thieu, handler Exception chung se bien loi sai vai tro cua @PreAuthorize thanh 500
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDenied(AccessDeniedException ex) {
        return createErrorResponse(HttpStatus.FORBIDDEN, "Access denied", "You do not have permission");
    }

    @ExceptionHandler(InvalidCatalogRequestException.class)
    public ResponseEntity<CatalogErrorResponse> handleInvalidCatalogRequest(InvalidCatalogRequestException ex) {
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
    public ResponseEntity<CatalogErrorResponse> handleCatalogConflict(CatalogConflictException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new CatalogErrorResponse(
            Timestamp.valueOf(LocalDateTime.now()),
            String.valueOf(HttpStatus.CONFLICT.value()),
            "Catalog conflict",
            ex.getMessage(),
            Map.of()
        ));
    }

    private ResponseEntity<ErrorResponse> createErrorResponse(HttpStatus status, String error, String message) {
        ErrorResponse errorResponse = new ErrorResponse(
                Timestamp.valueOf(LocalDateTime.now()),
                String.valueOf(status.value()),
                error,
                message);

        return new ResponseEntity<>(errorResponse, status);
    }

}
