package com.carsharing.payments.api.advice;

import com.carsharing.payments.application.port.InvalidWebhookException;
import com.carsharing.payments.application.port.PaymentProviderUnavailableException;
import com.carsharing.payments.domain.exception.AttemptLimitReachedException;
import com.carsharing.shared.api.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Payments' own error responses, before the shared {@code GlobalExceptionHandler}: a provider that cannot be reached
 * (503, the client may retry), a webhook that is not the provider's (400, logged without the body) and too many card
 * setups or trip payments (429 with Retry-After). Everything else falls through to the shared handler.
 */
@RestControllerAdvice(basePackages = "com.carsharing.payments")
@Order(Ordered.HIGHEST_PRECEDENCE)
public class PaymentsErrorHandler {

    private static final Logger log = LoggerFactory.getLogger(PaymentsErrorHandler.class);

    @ExceptionHandler(PaymentProviderUnavailableException.class)
    ResponseEntity<ErrorResponse> providerUnavailable(PaymentProviderUnavailableException ex,
                                                      HttpServletRequest request) {
        log.error("Payment provider call failed on {}: {}", request.getRequestURI(), ex.getMessage());
        return build(HttpStatus.SERVICE_UNAVAILABLE,
                "Payments are not available right now. Nothing was charged. Please try again in a moment.", request);
    }

    @ExceptionHandler(InvalidWebhookException.class)
    ResponseEntity<ErrorResponse> invalidWebhook(InvalidWebhookException ex, HttpServletRequest request) {
        log.warn("Rejected a payment webhook: {}", ex.getMessage());
        return build(HttpStatus.BAD_REQUEST, "Invalid webhook", request);
    }

    @ExceptionHandler(AttemptLimitReachedException.class)
    ResponseEntity<ErrorResponse> tooManyAttempts(AttemptLimitReachedException ex, HttpServletRequest request) {
        long seconds = Math.max(1, Duration.between(Instant.now(), ex.getRetryAt()).toSeconds());
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(seconds))
                .body(body(HttpStatus.TOO_MANY_REQUESTS, ex.getMessage(), request));
    }

    private static ResponseEntity<ErrorResponse> build(HttpStatus status, String message, HttpServletRequest request) {
        return ResponseEntity.status(status).body(body(status, message, request));
    }

    private static ErrorResponse body(HttpStatus status, String message, HttpServletRequest request) {
        return new ErrorResponse(request.getRequestURI(), status.value(), status.getReasonPhrase(), message, Map.of(),
                Instant.now());
    }
}
