package com.carsharing.shared.infrastructure.security;

import com.carsharing.shared.security.enums.AccountKind;
import com.carsharing.shared.security.AuthenticatedUser;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/**
 * Turns a validated access token into an authentication.
 * <p>
 * The role is the Keycloak realm role in {@code realm_access.roles} ({@code RENTER}, {@code HOST} or
 * {@code STAFF}), cross-checked against the issuer: a token gets its realm's role only, so a {@code HOST} role in a
 * renters-realm token grants nothing. A token without its realm's role is still authenticated but reaches no
 * role-protected endpoint (403); removing the role in Keycloak is how a login is locked out without deleting it.
 * The kind's extra roles ({@link AccountKind#extraRoles()}, for example a staff {@code SUPERVISOR}) are granted only
 * next to its own role.
 * <p>
 * The identity is (issuer, {@code sub}), never the email: the issuer fixes the kind, the {@code sub} is the account
 * id inside that kind. The principal name is {@code <kind>:<sub>} (for example {@code host:9f8e...}), which
 * auditing records.
 */
@Slf4j
class RealmJwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private static final String REALM_ACCESS = "realm_access";
    private static final String ROLES = "roles";

    private final AccountKind kind;

    RealmJwtAuthenticationConverter(AccountKind kind) {
        this.kind = kind;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        String name = AuthenticatedUser.auditorName(kind, UUID.fromString(jwt.getSubject()));
        Collection<?> roles = realmRoles(jwt);
        List<GrantedAuthority> authorities = new ArrayList<>();
        if (roles.contains(kind.role())) {
            authorities.add(new SimpleGrantedAuthority(kind.authority()));
            kind.extraRoles().stream().filter(roles::contains)
                    .forEach(extra -> authorities.add(new SimpleGrantedAuthority("ROLE_" + extra)));
        }
        if (authorities.isEmpty()) {
            log.warn("Token of {} has no {} realm role; it gets no role", name, kind.role());
        }
        return new JwtAuthenticationToken(jwt, authorities, name);
    }

    private static Collection<?> realmRoles(Jwt jwt) {
        Map<String, Object> realmAccess = jwt.getClaimAsMap(REALM_ACCESS);
        if (Objects.nonNull(realmAccess) && realmAccess.get(ROLES) instanceof Collection<?> roles) {
            return roles;
        }
        return List.of();
    }
}
