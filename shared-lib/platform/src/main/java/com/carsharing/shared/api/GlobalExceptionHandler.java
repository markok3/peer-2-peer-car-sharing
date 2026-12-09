package com.carsharing.shared.api;

import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.FieldRuleViolationException;
import com.carsharing.shared.domain.ServiceUnavailableException;
import com.carsharing.shared.domain.TooManyAttemptsException;
import com.carsharing.shared.domain.ForbiddenOperationException;
import com.carsharing.shared.domain.NotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Maps domain and validation exceptions to HTTP responses for all modules.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(NotFoundException.class)
    ResponseEntity<ErrorResponse> handleNotFound(NotFoundException ex, HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND, ex.getMessage(), Map.of(), request);
    }

    @ExceptionHandler(ForbiddenOperationException.class)
    ResponseEntity<ErrorResponse> handleForbidden(ForbiddenOperationException ex, HttpServletRequest request) {
        return build(HttpStatus.FORBIDDEN, ex.getMessage(), Map.of(), request);
    }

    @ExceptionHandler(BusinessRuleViolationException.class)
    ResponseEntity<ErrorResponse> handleBusinessRule(BusinessRuleViolationException ex, HttpServletRequest request) {
        return build(HttpStatus.UNPROCESSABLE_CONTENT, ex.getMessage(), Map.of(), request);
    }

    /** A rule about one field (a wrong current password, a taken email): 422 with the message under that field. */
    @ExceptionHandler(FieldRuleViolationException.class)
    ResponseEntity<ErrorResponse> handleFieldRule(FieldRuleViolationException ex, HttpServletRequest request) {
        return build(HttpStatus.UNPROCESSABLE_CONTENT, ex.getMessage(), Map.of(ex.getField(), ex.getMessage()),
                request);
    }

    @ExceptionHandler(TooManyAttemptsException.class)
    ResponseEntity<ErrorResponse> handleTooManyAttempts(TooManyAttemptsException ex, HttpServletRequest request) {
        ResponseEntity<ErrorResponse> response = build(HttpStatus.TOO_MANY_REQUESTS, ex.getMessage(), Map.of(),
                request);
        return ResponseEntity.status(response.getStatusCode())
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(Math.max(1, ex.getRetryAfter().toSeconds())))
                .body(response.getBody());
    }

    /** An outside service (for example the SMS provider) could not be reached: nothing was changed. */
    @ExceptionHandler(ServiceUnavailableException.class)
    ResponseEntity<ErrorResponse> handleServiceUnavailable(ServiceUnavailableException ex,
                                                           HttpServletRequest request) {
        log.error("Outside service call failed on {}", request.getRequestURI(), ex);
        return build(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage(), Map.of(), request);
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    ResponseEntity<ErrorResponse> handleConcurrentChange(ObjectOptimisticLockingFailureException ex,
                                                         HttpServletRequest request) {
        return build(HttpStatus.CONFLICT, "The resource was changed by someone else. Reload and try again.",
                Map.of(), request);
    }

    /**
     * A unique key was hit by two concurrent requests (for example the first login linking the same account twice).
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ErrorResponse> handleDataConflict(DataIntegrityViolationException ex, HttpServletRequest request) {
        return build(HttpStatus.CONFLICT, "The resource was changed at the same time. Try again.", Map.of(), request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex, HttpServletRequest request) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(error -> fieldErrors.putIfAbsent(error.getField(), error.getDefaultMessage()));
        return build(HttpStatus.BAD_REQUEST, "Request validation failed", fieldErrors, request);
    }

    @ExceptionHandler({MissingRequestHeaderException.class, MethodArgumentTypeMismatchException.class,
            HttpMessageNotReadableException.class})
    ResponseEntity<ErrorResponse> handleBadRequest(Exception ex, HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, ex.getMessage(), Map.of(), request);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<ErrorResponse> handleNoResource(NoResourceFoundException ex, HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND, ex.getMessage(), Map.of(), request);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ErrorResponse> handleUnexpected(Exception ex, HttpServletRequest request) {
        if (ex instanceof org.springframework.web.ErrorResponse springError) {
            return handleSpringMvcError(springError, request);
        }
        log.error("Unexpected error on {}", request.getRequestURI(), ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected error", Map.of(), request);
    }

    /**
     * Spring MVC's own request errors (a method the path doesn't support, a missing query parameter, an unsupported
     * media type, a {@code ResponseStatusException}) carry their status: answer with it (405, 400, 415, ...) and its
     * headers ({@code Allow}), never with a 500.
     */
    private ResponseEntity<ErrorResponse> handleSpringMvcError(org.springframework.web.ErrorResponse springError,
                                                               HttpServletRequest request) {
        HttpStatus status = HttpStatus.resolve(springError.getStatusCode().value());
        if (Objects.isNull(status) || status.is5xxServerError()) {
            log.error("Request failed on {}", request.getRequestURI(), (Throwable) springError);
        }
        HttpStatus answered = Objects.requireNonNullElse(status, HttpStatus.INTERNAL_SERVER_ERROR);
        String detail = Objects.requireNonNullElse(springError.getBody().getDetail(), answered.getReasonPhrase());
        ResponseEntity<ErrorResponse> response = build(answered, detail, Map.of(), request);
        return ResponseEntity.status(answered).headers(springError.getHeaders()).body(response.getBody());
    }

    private ResponseEntity<ErrorResponse> build(HttpStatus status, String message, Map<String, String> fieldErrors,
                                                HttpServletRequest request) {
        ErrorResponse body = new ErrorResponse(request.getRequestURI(), status.value(), status.getReasonPhrase(),
                message, fieldErrors, Instant.now());
        return ResponseEntity.status(status).body(body);
    }
}
