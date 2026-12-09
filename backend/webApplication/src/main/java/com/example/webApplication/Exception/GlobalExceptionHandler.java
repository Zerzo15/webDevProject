package com.example.webApplication.Exception;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;

import com.example.webApplication.Dto.CatalogErrorResponse;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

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

    @ExceptionHandler(TooManyRequestsException.class)
    public ResponseEntity<ErrorResponse> handleTooManyRequests(TooManyRequestsException ex) {
        ErrorResponse errorResponse = new ErrorResponse(
            Timestamp.valueOf(LocalDateTime.now()),
            String.valueOf(HttpStatus.TOO_MANY_REQUESTS.value()),
            "Too many requests",
            ex.getMessage()
        );
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
            .header(HttpHeaders.RETRY_AFTER, String.valueOf(ex.getRetryAfterSeconds()))
            .body(errorResponse);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDeniedException(AccessDeniedException ex) {
        return createErrorResponse(HttpStatus.FORBIDDEN, "Access denied", "You do not have permission to perform this action");
    }

    @ExceptionHandler(InvalidVoucherException.class)
    public ResponseEntity<ErrorResponse> handleInvalidVoucher(InvalidVoucherException ex) {
        return createErrorResponse(HttpStatus.BAD_REQUEST, "Invalid voucher", ex.getMessage());
    }

    @ExceptionHandler(VoucherConflictException.class)
    public ResponseEntity<ErrorResponse> handleVoucherConflict(VoucherConflictException ex) {
        return createErrorResponse(HttpStatus.CONFLICT, "Voucher conflict", ex.getMessage());
    }

    /** message la ma ly do (VD: VOUCHER_EXPIRED) de giao dien tu dich. */
    @ExceptionHandler(VoucherNotApplicableException.class)
    public ResponseEntity<ErrorResponse> handleVoucherNotApplicable(VoucherNotApplicableException ex) {
        return createErrorResponse(HttpStatus.CONFLICT, "Voucher not applicable", ex.getMessage());
    }

    @ExceptionHandler(InvalidCheckoutException.class)
    public ResponseEntity<ErrorResponse> handleInvalidCheckout(InvalidCheckoutException ex) {
        return createErrorResponse(HttpStatus.BAD_REQUEST, "Invalid checkout", ex.getMessage());
    }

    @ExceptionHandler(PriceChangedException.class)
    public ResponseEntity<ErrorResponse> handlePriceChanged(PriceChangedException ex) {
        return createErrorResponse(HttpStatus.CONFLICT, "Price changed", ex.getMessage());
    }

    @ExceptionHandler(InvalidOrderRequestException.class)
    public ResponseEntity<ErrorResponse> handleInvalidOrderRequest(InvalidOrderRequestException ex) {
        return createErrorResponse(HttpStatus.BAD_REQUEST, "Invalid order request", ex.getMessage());
    }

    // Sai kieu du lieu tren duong dan hoac tham so, VD: /api/orders/abc
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return createErrorResponse(HttpStatus.BAD_REQUEST, "Invalid request", "Invalid value for " + ex.getName());
    }

    // Body khong doc duoc, VD: JSON thieu dau ngoac
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadableBody(HttpMessageNotReadableException ex) {
        return createErrorResponse(HttpStatus.BAD_REQUEST, "Invalid request", "Request body is not valid");
    }

    /**
     * Loi con lai. Khong gui ex.getMessage() ra ngoai vi co the lo ten bang, ten lop.
     * Loi san cua Spring (sai phuong thuc, thieu tham so, sai duong dan) giu nguyen ma 4xx.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleException(Exception ex) {
        if (ex instanceof org.springframework.web.ErrorResponse springError
                && springError.getStatusCode().is4xxClientError()) {
            HttpStatus status = HttpStatus.valueOf(springError.getStatusCode().value());
            return createErrorResponse(status, "Invalid request", status.getReasonPhrase());
        }
        log.error("Unexpected error", ex);
        return createErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR,
                "An unexpected error occurred", "Please try again later");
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

    @ExceptionHandler(InvalidInventoryRequestException.class)
    public ResponseEntity<ErrorResponse> handleInvalidInventoryRequest(InvalidInventoryRequestException ex) {
        return createErrorResponse(HttpStatus.BAD_REQUEST, "Invalid inventory request", ex.getMessage());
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
        return ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE).body(new CatalogErrorResponse(
            Timestamp.valueOf(LocalDateTime.now()),
            String.valueOf(HttpStatus.CONTENT_TOO_LARGE.value()),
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
