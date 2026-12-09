package com.carsharing.gateway.config;

import java.net.InetSocketAddress;
import java.security.Principal;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.cloud.gateway.support.ipresolver.XForwardedRemoteAddressResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Who a rate limit counts (the RequestRateLimiter routes in application.yml): a signed-in account by its token
 * (issuer and subject, so a renter and a host never share a bucket), anyone else by client address. The address is
 * the X-Forwarded-For entry added by the last trusted proxy ({@code app.rate-limits.trusted-proxies}: the Ingress in
 * Kubernetes; the web app's server passes on what the Ingress gave it), or the connection's address without one.
 */
@Configuration
public class RateLimitConfig {

    @Bean
    KeyResolver accountOrAddressKeyResolver(@Value("${app.rate-limits.trusted-proxies:1}") int trustedProxies) {
        XForwardedRemoteAddressResolver addresses = XForwardedRemoteAddressResolver.maxTrustedIndex(trustedProxies);
        return exchange -> exchange.getPrincipal()
                .flatMap(RateLimitConfig::accountKey)
                .switchIfEmpty(Mono.fromSupplier(() -> "address:" + addressOf(exchange, addresses)));
    }

    private static Mono<String> accountKey(Principal principal) {
        if (principal instanceof JwtAuthenticationToken token) {
            return Mono.just("account:" + token.getToken().getIssuer() + ":" + token.getName());
        }
        return Mono.empty();
    }

    private static String addressOf(ServerWebExchange exchange, XForwardedRemoteAddressResolver addresses) {
        InetSocketAddress address = addresses.resolve(exchange);
        if (Objects.isNull(address)) {
            return "unknown";
        }
        return Objects.nonNull(address.getAddress()) ? address.getAddress().getHostAddress() : address.getHostString();
    }
}
