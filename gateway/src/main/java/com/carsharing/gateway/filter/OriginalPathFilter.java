package com.carsharing.gateway.filter;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * Remembers the path the caller asked for, so the circuit breaker's fallback (a forward to
 * {@code /fallback/unavailable}, which resets the routing attributes) can still name it in its 503.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class OriginalPathFilter implements WebFilter {

    public static final String ORIGINAL_PATH_ATTR = OriginalPathFilter.class.getName() + ".path";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        exchange.getAttributes().putIfAbsent(ORIGINAL_PATH_ATTR, exchange.getRequest().getPath().value());
        return chain.filter(exchange);
    }
}
