package com.carsharing.shared.infrastructure.security;

import com.carsharing.shared.security.StaffRoles;
import com.carsharing.shared.security.enums.AccountKind;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationProvider;
import org.springframework.security.oauth2.server.resource.authentication.JwtIssuerAuthenticationManagerResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * The API is a stateless OAuth2 resource server. It trusts access tokens from exactly three Keycloak realms
 * ({@code renters}, {@code hosts}, {@code staff}), an explicit allow-list; any other issuer gets 401.
 * The role comes from the token's realm role, cross-checked against the issuer (see {@link RealmJwtAuthenticationConverter}).
 * <p>
 * This class answers "is the token valid, and may this kind of account call this endpoint at all?".
 * Whether the business allows the action (owning the listing, a verified license, an active host) is decided by the
 * aggregates, never here.
 */
@Configuration
@EnableWebSecurity
@EnableConfigurationProperties(SecurityProperties.class)
@RequiredArgsConstructor
public class SecurityConfig {

    private static final String RENTER = AccountKind.RENTER.role();
    private static final String HOST = AccountKind.HOST.role();
    private static final String STAFF = AccountKind.STAFF.role();

    private final SecurityProperties properties;

    /**
     * Service-to-service queries ({@code /internal/**}, migration D13): only a client-credentials token of the
     * {@code services} realm with the audience {@code carsharing-internal}; user tokens get 401. The gateway never
     * routes these paths, so only other services inside the network reach them.
     */
    @Bean
    @Order(1)
    SecurityFilterChain internalCallsFilterChain(HttpSecurity http) throws Exception {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(properties.servicesJwkSetUri()).build();
        OAuth2TokenValidator<Jwt> audience = new JwtClaimValidator<List<String>>(JwtClaimNames.AUD,
                aud -> Objects.nonNull(aud) && aud.contains(properties.internalAudience()));
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(properties.servicesIssuer()), audience));
        http
                .securityMatcher("/internal/**")
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt.decoder(decoder)));
        return http.build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)            // stateless API, no cookies
                .cors(Customizer.withDefaults())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**",
                                "/actuator/health", "/actuator/health/liveness", "/actuator/health/readiness",
                                "/actuator/info").permitAll()
                        // Circuit breaker states of a service's calls to other services (only where exposed) and
                        // the metrics Prometheus scrapes (step 12 v4). The gateway never routes /actuator, so only
                        // the network reaches them.
                        .requestMatchers("/actuator/circuitbreakers", "/actuator/circuitbreakers/**",
                                "/actuator/circuitbreakerevents", "/actuator/circuitbreakerevents/**",
                                "/actuator/prometheus").permitAll()
                        // The ID verification provider's decisions (signed, checked in the renters module) and the
                        // fake provider's page for local development (only served when app.renters.license-verification.provider=fake).
                        .requestMatchers(HttpMethod.POST, "/api/v1/webhooks/license-checks").permitAll()
                        .requestMatchers("/api/v1/dev/fake-license-checks/**").permitAll()
                        // The payment provider's events (signed; checked in the payments and balances modules) and which card
                        // fields to show (no keys in it).
                        .requestMatchers(HttpMethod.POST, "/api/v1/webhooks/payments").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/webhooks/payout-accounts").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/payments/config").permitAll()
                        .requestMatchers("/api/v1/payments/me/**").hasRole(RENTER)
                        // Security deposit v1: the trip's renter or host (checked in the service)
                        .requestMatchers(HttpMethod.GET, "/api/v1/payments/trip-deposits/**").hasAnyRole(RENTER, HOST)
                        // Extra mileage v1: a trip's charge for extra kilometres, its renter or host (checked in the service)
                        .requestMatchers(HttpMethod.GET, "/api/v1/payments/mileage-charges",
                                "/api/v1/payments/mileage-charges/**").hasAnyRole(RENTER, HOST)
                        .requestMatchers("/api/v1/balances/me", "/api/v1/balances/me/**").hasRole(HOST)
                        // Support v6: supervisors read the staff audit log and terminate accounts.
                        .requestMatchers("/api/v1/admin/audit-log", "/api/v1/admin/audit-log/**",
                                "/api/v1/admin/renters/*/termination", "/api/v1/admin/hosts/*/termination")
                        .hasRole(StaffRoles.SUPERVISOR)
                        .requestMatchers("/api/v1/admin/**").hasRole(STAFF)
                        .requestMatchers("/api/v1/renters/**").hasRole(RENTER)
                        .requestMatchers("/api/v1/hosts/**").hasRole(HOST)
                        .requestMatchers(HttpMethod.GET, "/api/v1/listings/mine", "/api/v1/listings/mine/**").hasRole(HOST)
                        .requestMatchers(HttpMethod.GET, "/api/v1/listings/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/media/images", "/api/v1/media/images/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/car-calendars/**").permitAll()
                        .requestMatchers("/api/v1/host-calendars/**").hasRole(HOST)
                        .requestMatchers("/api/v1/host-performance").hasRole(HOST)
                        .requestMatchers("/api/v1/listings/**").hasRole(HOST)
                        .requestMatchers(HttpMethod.POST, "/api/v1/bookings").hasRole(RENTER)
                        .requestMatchers(HttpMethod.POST, "/api/v1/bookings/*/acceptance", "/api/v1/bookings/*/decline")
                        .hasRole(HOST)
                        .requestMatchers(HttpMethod.POST, "/api/v1/bookings/*/trip-start", "/api/v1/bookings/*/completion")
                        .hasRole(RENTER)
                        .requestMatchers(HttpMethod.POST, "/api/v1/bookings/*/early-return/acceptance",
                                "/api/v1/bookings/*/early-return/decline")
                        .hasRole(HOST)
                        .requestMatchers(HttpMethod.POST, "/api/v1/bookings/*/early-return",
                                "/api/v1/bookings/*/early-return/withdrawal")
                        .hasRole(RENTER)
                        .requestMatchers("/api/v1/bookings/**").hasAnyRole(RENTER, HOST)
                        .requestMatchers("/api/v1/favourites", "/api/v1/favourites/**").hasRole(RENTER)
                        .requestMatchers(HttpMethod.GET, "/api/v1/car-damages/history").hasRole(HOST)
                        .requestMatchers(HttpMethod.GET, "/api/v1/car-damages").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/car-damages/*/repair").hasRole(HOST)
                        // Messaging: the WebSocket handshake is open, its STOMP CONNECT is authenticated by a
                        // single-use ticket from /api/v1/messaging/realtime-tickets (messaging module).
                        .requestMatchers("/ws", "/ws/**").permitAll()
                        .requestMatchers("/api/v1/conversations/**", "/api/v1/messaging/**").hasAnyRole(RENTER, HOST)
                        // Reviews: car reviews are public; a host's own list and rating, renters' reviews for hosts.
                        .requestMatchers(HttpMethod.GET, "/api/v1/car-reviews/mine", "/api/v1/car-reviews/mine/**")
                        .hasRole(HOST)
                        .requestMatchers(HttpMethod.GET, "/api/v1/car-reviews").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/renter-reviews/mine").hasRole(RENTER)
                        .requestMatchers(HttpMethod.GET, "/api/v1/renter-reviews").hasRole(HOST)
                        .requestMatchers(HttpMethod.PUT, "/api/v1/trip-reviews/*/car-review").hasRole(RENTER)
                        .requestMatchers(HttpMethod.PUT, "/api/v1/trip-reviews/*/renter-review",
                                "/api/v1/trip-reviews/*/car-review/reply").hasRole(HOST)
                        .requestMatchers("/api/v1/trip-reviews/**").hasAnyRole(RENTER, HOST)
                        .requestMatchers(HttpMethod.GET, "/api/v1/trip-inspections/**").hasAnyRole(RENTER, HOST)
                        .requestMatchers("/api/v1/trip-inspections/**").hasRole(RENTER)
                        // Support: renters and hosts write to support here; staff work cases under /admin/support.
                        .requestMatchers("/api/v1/support/**").hasAnyRole(RENTER, HOST)
                        // Damage claims: hosts file and withdraw, renters answer; both read and comment.
                        .requestMatchers(HttpMethod.GET, "/api/v1/claims/filing", "/api/v1/claims/mine").hasRole(HOST)
                        .requestMatchers(HttpMethod.POST, "/api/v1/claims", "/api/v1/claims/*/withdrawal").hasRole(HOST)
                        .requestMatchers(HttpMethod.GET, "/api/v1/claims/about-me").hasRole(RENTER)
                        .requestMatchers(HttpMethod.POST, "/api/v1/claims/*/answer").hasRole(RENTER)
                        .requestMatchers("/api/v1/claims", "/api/v1/claims/**").hasAnyRole(RENTER, HOST)
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2.authenticationManagerResolver(issuerResolver()));
        return http.build();
    }

    /**
     * Picks the realm by the token's {@code iss}, from an explicit allow-list (Spring Security's "dynamic tenants"
     * setup). {@code JwtIssuerAuthenticationManagerResolver.fromTrustedIssuers(...)} does the same lookup but cannot
     * add the audience check or the role converter, so the managers are built here.
     * Tokens from any other issuer are rejected (401). The decoder of each realm is created on its first token and
     * fetches the realm's keys only then, so the API starts even when Keycloak is down.
     */
    private JwtIssuerAuthenticationManagerResolver issuerResolver() {
        Map<String, AccountKind> trustedIssuers = Arrays.stream(AccountKind.values())
                .collect(Collectors.toMap(properties::issuerOf, Function.identity()));
        Map<String, AuthenticationManager> managers = new ConcurrentHashMap<>();
        return new JwtIssuerAuthenticationManagerResolver(issuer -> {
            AccountKind kind = trustedIssuers.get(issuer);
            return Objects.isNull(kind) ? null : managers.computeIfAbsent(issuer, i -> authenticationManager(i, kind));
        });
    }

    private AuthenticationManager authenticationManager(String issuer, AccountKind kind) {
        // The keys come straight from Keycloak; the issuer is still checked against the public URL in the token.
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(properties.jwkSetUriOf(kind)).build();
        OAuth2TokenValidator<Jwt> audience = new JwtClaimValidator<List<String>>(JwtClaimNames.AUD,
                aud -> Objects.nonNull(aud) && aud.contains(properties.audience()));
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer(issuer),
                audience));
        JwtAuthenticationProvider provider = new JwtAuthenticationProvider(decoder);
        provider.setJwtAuthenticationConverter(new RealmJwtAuthenticationConverter(kind));
        return provider::authenticate;
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(properties.corsAllowedOrigins());
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Support-Case"));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", cors);
        return source;
    }
}
