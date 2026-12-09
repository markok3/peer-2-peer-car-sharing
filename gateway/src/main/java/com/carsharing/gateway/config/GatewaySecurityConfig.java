package com.carsharing.gateway.config;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.ReactiveAuthenticationManager;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtIssuerReactiveAuthenticationManagerResolver;
import org.springframework.security.oauth2.server.resource.authentication.JwtReactiveAuthenticationManager;
import org.springframework.security.web.server.SecurityWebFilterChain;
import reactor.core.publisher.Mono;

/**
 * The gateway checks tokens, the services decide roles (defence in depth). A request with a bearer token from an
 * issuer outside the allow-list, with a bad signature, a wrong audience or past its expiry gets 401 here and never
 * reaches a service; a request without a token goes on (public endpoints, webhooks, the WebSocket handshake), and the
 * service's own {@code SecurityConfig} answers it. The {@code Authorization} header is passed on unchanged.
 */
@Configuration
@EnableWebFluxSecurity
@RequiredArgsConstructor
public class GatewaySecurityConfig {

    private final GatewaySecurityProperties properties;

    private final Map<String, Mono<ReactiveAuthenticationManager>> managers = new ConcurrentHashMap<>();

    @Bean
    SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .logout(ServerHttpSecurity.LogoutSpec::disable)
                .authorizeExchange(exchanges -> exchanges.anyExchange().permitAll())
                .oauth2ResourceServer(oauth2 -> oauth2.authenticationManagerResolver(issuerResolver()))
                .build();
    }

    /** One decoder per trusted realm, created on its first token; any other issuer is refused. */
    private JwtIssuerReactiveAuthenticationManagerResolver issuerResolver() {
        Map<String, String> realmByIssuer = properties.realms().stream()
                .collect(Collectors.toMap(properties::issuerOf, Function.identity()));
        return new JwtIssuerReactiveAuthenticationManagerResolver(issuer -> {
            String realm = realmByIssuer.get(issuer);
            return Objects.isNull(realm)
                    ? Mono.empty()
                    : managers.computeIfAbsent(issuer, i -> Mono.just(authenticationManager(i, realm)));
        });
    }

    private ReactiveAuthenticationManager authenticationManager(String issuer, String realm) {
        NimbusReactiveJwtDecoder decoder = NimbusReactiveJwtDecoder.withJwkSetUri(properties.jwkSetUriOf(realm)).build();
        OAuth2TokenValidator<Jwt> audience = new JwtClaimValidator<List<String>>(JwtClaimNames.AUD,
                aud -> Objects.nonNull(aud) && aud.contains(properties.audience()));
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer(issuer),
                audience));
        return new JwtReactiveAuthenticationManager(decoder);
    }
}
