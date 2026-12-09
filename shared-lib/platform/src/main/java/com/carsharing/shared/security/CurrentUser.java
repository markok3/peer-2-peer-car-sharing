package com.carsharing.shared.security;

import com.carsharing.shared.security.enums.AccountKind;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/**
 * Reads the {@link AuthenticatedUser} of the current request from the Spring Security context.
 * Empty outside an authenticated request (for example in asynchronous event listeners).
 */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static Optional<AuthenticatedUser> find() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken token)) {
            return Optional.empty();
        }
        Optional<AccountKind> kind = token.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .map(AccountKind::fromAuthority)
                .flatMap(Optional::stream)
                .findFirst();
        Jwt jwt = token.getToken();
        return kind.map(k -> new AuthenticatedUser(UUID.fromString(jwt.getSubject()), k,
                jwt.getClaimAsString("email"), jwt.getClaimAsString("given_name"),
                jwt.getClaimAsString("family_name"), jwt.getClaimAsString("sid")));
    }

    /** Whether the current request's token was granted the realm role, for example {@code SUPERVISOR}. */
    public static boolean hasRole(String role) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return Objects.nonNull(authentication) && authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(("ROLE_" + role)::equals);
    }

    public static AuthenticatedUser require() {
        return find().orElseThrow(() -> new AuthenticationCredentialsNotFoundException("No logged-in account"));
    }
}
