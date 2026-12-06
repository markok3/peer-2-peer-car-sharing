package com.carsharing.shared.audit;

import com.carsharing.shared.api.ApiHeaders;
import java.util.Optional;
import org.springframework.data.domain.AuditorAware;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Registers who performs each change. Spring Data auditing uses it to fill {@code createdBy} and {@code updatedBy}
 * on {@link com.carsharing.shared.infrastructure.persistence.BaseEntity}, and the Envers revision listener uses it
 * to stamp each history revision. Enabled with {@code @EnableJpaAuditing(auditorAwareRef = "auditAwareImpl")}.
 * <p>
 * Until authentication is added, the auditor is the account in the {@code X-Account-Id} header. Changes made outside
 * an HTTP request (event listeners) are recorded as {@value #SYSTEM}; requests without the header as
 * {@value #ANONYMOUS}. With Spring Security, return the authenticated principal's name here instead.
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
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            return Optional.of(SYSTEM);
        }
        String accountId = attributes.getRequest().getHeader(ApiHeaders.ACCOUNT_ID);
        return Optional.of(accountId == null || accountId.isBlank() ? ANONYMOUS : accountId.strip());
    }
}
