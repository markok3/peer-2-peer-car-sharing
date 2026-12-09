package com.carsharing.gateway.filter;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/** Tells the caller the trace id of its request ({@code X-Trace-Id}), to find it in Grafana (as in the course). */
@Component
@RequiredArgsConstructor
public class TraceIdResponseFilter implements GlobalFilter {

    public static final String TRACE_ID_HEADER = "X-Trace-Id";

    private final Tracer tracer;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        exchange.getResponse().beforeCommit(() -> {
            Span span = tracer.currentSpan();
            if (Objects.nonNull(span)) {
                exchange.getResponse().getHeaders().set(TRACE_ID_HEADER, span.context().traceId());
            }
            return Mono.empty();
        });
        return chain.filter(exchange);
    }
}
