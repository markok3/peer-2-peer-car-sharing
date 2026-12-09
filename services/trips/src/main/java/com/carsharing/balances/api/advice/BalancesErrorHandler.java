package com.carsharing.balances.api.advice;

import com.carsharing.balances.application.port.InvalidWebhookException;
import com.carsharing.balances.application.port.PayoutAccountRefusedException;
import com.carsharing.balances.application.port.PayoutProviderUnavailableException;
import com.carsharing.shared.api.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Balances' own error responses, before the shared {@code GlobalExceptionHandler}: a payout provider that cannot be
 * reached (503, the client may retry), a payout account the provider refuses to set up (422, retrying won't help) and
 * a webhook that is not the provider's (400, logged without the body).
 */
@RestControllerAdvice(basePackages = "com.carsharing.balances")
@Order(Ordered.HIGHEST_PRECEDENCE)
public class BalancesErrorHandler {

    private static final Logger log = LoggerFactory.getLogger(BalancesErrorHandler.class);

    @ExceptionHandler(PayoutProviderUnavailableException.class)
    ResponseEntity<ErrorResponse> providerUnavailable(PayoutProviderUnavailableException ex,
                                                      HttpServletRequest request) {
        log.error("Payout provider call failed on {}: {}", request.getRequestURI(), ex.getMessage());
        return build(HttpStatus.SERVICE_UNAVAILABLE,
                "Payouts are not available right now. Please try again in a moment.", request);
    }

    @ExceptionHandler(PayoutAccountRefusedException.class)
    ResponseEntity<ErrorResponse> accountRefused(PayoutAccountRefusedException ex, HttpServletRequest request) {
        log.error("Payout account refused on {}: {}", request.getRequestURI(), ex.getMessage());
        return build(HttpStatus.UNPROCESSABLE_CONTENT,
                "Payouts can't be set up for your account yet. Please contact support.", request);
    }

    @ExceptionHandler(InvalidWebhookException.class)
    ResponseEntity<ErrorResponse> invalidWebhook(InvalidWebhookException ex, HttpServletRequest request) {
        log.warn("Rejected a payout account webhook: {}", ex.getMessage());
        return build(HttpStatus.BAD_REQUEST, "Invalid webhook", request);
    }

    private static ResponseEntity<ErrorResponse> build(HttpStatus status, String message, HttpServletRequest request) {
        return ResponseEntity.status(status).body(new ErrorResponse(request.getRequestURI(), status.value(),
                status.getReasonPhrase(), message, Map.of(), Instant.now()));
    }
}
