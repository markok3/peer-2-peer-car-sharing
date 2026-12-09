package com.carsharing.shared.audit;

import java.util.Objects;
import java.util.Optional;
import org.springframework.data.domain.AuditorAware;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;

/**
 * Registers who performs each change. Spring Data auditing uses it to fill {@code createdBy} and {@code updatedBy}
 * on {@link com.carsharing.shared.domain.BaseEntity}, and the Envers revision listener uses it
 * to stamp each history revision. Enabled with {@code @EnableJpaAuditing(auditorAwareRef = "auditAwareImpl")}.
 * <p>
 * The auditor is the logged-in account as {@code <kind>:<keycloak sub>} (for example {@code renter:6f1c...},
 * {@code host:9f8e...}, {@code staff:...}). Changes made outside an HTTP request (event listeners) are recorded as
 * {@value #SYSTEM}; requests without a token as {@value #ANONYMOUS}.
 */
@Component("auditAwareImpl")
public class AuditAwareImpl implements AuditorAware<String> {

    public static final String SYSTEM = "SYSTEM";
    public static final String ANONYMOUS = "ANONYMOUS";

    /**
     * Returns the current auditor of the application.
     *
     * @return the current auditor.
     */
    @Override
    public Optional<String> getCurrentAuditor() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken token) {
            return Optional.of(token.getName());
        }
        return Optional.of(Objects.isNull(RequestContextHolder.getRequestAttributes()) ? SYSTEM : ANONYMOUS);
    }
}
