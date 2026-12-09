package com.carsharing.support.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * A support case was solved; the requester may rate the help.
 *
 * @param solvedBy {@code AGENT}, {@code REQUESTER} (they said it is solved) or {@code SYSTEM} (no answer from the
 *                 requester for a while)
 */
@Externalized("carsharing.support.cases::#{caseId()}")
public record SupportCaseSolved(UUID eventId, Instant occurredAt, UUID caseId, String requesterKind,
                                UUID requesterId, String subject, String solvedBy) implements DomainEvent {

    public static SupportCaseSolved of(UUID caseId, String requesterKind, UUID requesterId, String subject,
                                       String solvedBy, Instant occurredAt) {
        return new SupportCaseSolved(UUID.randomUUID(), occurredAt, caseId, requesterKind, requesterId, subject,
                solvedBy);
    }
}
