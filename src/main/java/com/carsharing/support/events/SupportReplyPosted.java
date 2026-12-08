package com.carsharing.support.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * An agent answered the requester in the case's thread (a public reply; internal notes publish nothing).
 *
 * @param agentFirstName how the requester sees the agent
 * @param alsoSolved     the agent solved the case with this reply ({@link SupportCaseSolved} follows)
 */
@Externalized("carsharing.support.cases::#{caseId()}")
public record SupportReplyPosted(UUID eventId, Instant occurredAt, UUID caseId, String requesterKind,
                                 UUID requesterId, String subject, String agentFirstName, boolean alsoSolved)
        implements DomainEvent {

    public static SupportReplyPosted of(UUID caseId, String requesterKind, UUID requesterId, String subject,
                                        String agentFirstName, boolean alsoSolved, Instant occurredAt) {
        return new SupportReplyPosted(UUID.randomUUID(), occurredAt, caseId, requesterKind, requesterId, subject,
                agentFirstName, alsoSolved);
    }
}
