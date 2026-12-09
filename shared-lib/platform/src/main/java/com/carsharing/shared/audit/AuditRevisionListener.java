package com.carsharing.shared.audit;

import lombok.RequiredArgsConstructor;
import org.hibernate.envers.RevisionListener;
import org.springframework.data.domain.AuditorAware;
import org.springframework.stereotype.Component;

/**
 * Stamps each Envers revision with the same auditor Spring Data auditing uses ({@link AuditAwareImpl}).
 * Hibernate obtains this listener from the Spring context, so the auditor is injected.
 */
@Component
@RequiredArgsConstructor
public class AuditRevisionListener implements RevisionListener {

    private final AuditorAware<String> auditorAware;

    @Override
    public void newRevision(Object revisionEntity) {
        ((AuditRevision) revisionEntity)
                .setChangedBy(auditorAware.getCurrentAuditor().orElse(AuditAwareImpl.SYSTEM));
    }
}
