package com.carsharing.gateway.api;

import com.carsharing.gateway.filter.OriginalPathFilter;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Where a route's circuit breaker sends a request when the service is down, slow (past the response timeout) or its
 * breaker is open: 503 in the shape of the services' {@code ErrorResponse}, so the frontend shows its usual "try
 * again" message.
 */
@Slf4j
@RestController
public class FallbackController {

    @RequestMapping("/fallback/unavailable")
    public Mono<ResponseEntity<Map<String, Object>>> unavailable(ServerWebExchange exchange) {
        String path = Objects.requireNonNullElse(exchange.getAttribute(OriginalPathFilter.ORIGINAL_PATH_ATTR),
                exchange.getRequest().getPath().value());
        Throwable cause = exchange.getAttribute(ServerWebExchangeUtils.CIRCUITBREAKER_EXECUTION_EXCEPTION_ATTR);
        log.warn("Service unavailable for {}: {}", path, Objects.isNull(cause) ? "circuit open" : cause.toString());
        HttpStatus status = HttpStatus.SERVICE_UNAVAILABLE;
        Map<String, Object> body = Map.of(
                "path", path,
                "status", status.value(),
                "error", status.getReasonPhrase(),
                "message", "This part of the service is not available right now. Please try again in a moment.",
                "fieldErrors", Map.of(),
                "timestamp", Instant.now().toString());
        return Mono.just(ResponseEntity.status(status).body(body));
    }
}
