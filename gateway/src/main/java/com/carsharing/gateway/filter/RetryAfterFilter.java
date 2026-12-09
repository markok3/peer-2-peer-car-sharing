package com.carsharing.gateway.filter;

import java.util.Objects;
import java.util.Optional;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * A rate-limited request (429 from RequestRateLimiter) learns when to try again: {@code Retry-After} in whole seconds,
 * the time the bucket takes to refill the tokens the request needs (from the limiter's own X-RateLimit-* headers).
 * The services' own 429s carry their Retry-After already and keep it.
 */
@Component
public class RetryAfterFilter implements GlobalFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpResponse response = exchange.getResponse();
        response.beforeCommit(() -> {
            HttpHeaders headers = response.getHeaders();
            if (HttpStatus.TOO_MANY_REQUESTS.equals(response.getStatusCode())
                    && Objects.isNull(headers.getFirst(HttpHeaders.RETRY_AFTER))) {
                long rate = number(headers, "X-RateLimit-Replenish-Rate").filter(value -> value > 0).orElse(1L);
                long requested = number(headers, "X-RateLimit-Requested-Tokens").orElse(1L);
                headers.set(HttpHeaders.RETRY_AFTER, Long.toString(Math.max(1, (requested + rate - 1) / rate)));
            }
            return Mono.empty();
        });
        return chain.filter(exchange);
    }

    private static Optional<Long> number(HttpHeaders headers, String name) {
        try {
            return Optional.ofNullable(headers.getFirst(name)).map(Long::parseLong);
        } catch (NumberFormatException notANumber) {
            return Optional.empty();
        }
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
