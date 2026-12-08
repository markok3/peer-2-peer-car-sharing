package com.carsharing.support.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * A support case was opened.
 *
 * @param requesterKind {@code RENTER} or {@code HOST}: the account the case is about
 * @param topic         the case's topic, for example {@code TRIP_PROBLEM}
 * @param priority      {@code URGENT}, {@code HIGH}, {@code NORMAL} or {@code LOW}
 * @param origin        {@code REQUESTER} (they asked), {@code STAFF} (opened for them) or {@code SYSTEM}
 * @param internal      only staff see the case (opened by the system); the requester is never told
 */
@Externalized("carsharing.support.cases::#{caseId()}")
public record SupportCaseOpened(UUID eventId, Instant occurredAt, UUID caseId, String requesterKind,
                                UUID requesterId, String topic, String subject, String priority, String origin,
                                boolean internal) implements DomainEvent {

    public static SupportCaseOpened of(UUID caseId, String requesterKind, UUID requesterId, String topic,
                                       String subject, String priority, String origin, boolean internal,
                                       Instant occurredAt) {
        return new SupportCaseOpened(UUID.randomUUID(), occurredAt, caseId, requesterKind, requesterId, topic,
                subject, priority, origin, internal);
    }
}
