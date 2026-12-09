package com.carsharing.support.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * Support's reply on an urgent or high case is late (its due time passed without a reply). Reported once per due
 * time, so the assignee (or the team, while nobody has the case) can act.
 *
 * @param priority   {@code URGENT} or {@code HIGH}
 * @param internal   a staff-only case (opened by the system)
 * @param assigneeId the agent who has the case (its contact: {@link AgentContactDetailsChanged}); {@code null}: nobody
 * @param dueAt      when the reply was due
 */
@Externalized("carsharing.support.cases::#{caseId()}")
public record SupportReplyOverdue(UUID eventId, Instant occurredAt, UUID caseId, String subject, String priority,
                                  boolean internal, UUID assigneeId, Instant dueAt) implements DomainEvent {

    public static SupportReplyOverdue of(UUID caseId, String subject, String priority, boolean internal,
                                         UUID assigneeId, Instant dueAt, Instant occurredAt) {
        return new SupportReplyOverdue(UUID.randomUUID(), occurredAt, caseId, subject, priority, internal, assigneeId,
                dueAt);
    }
}
