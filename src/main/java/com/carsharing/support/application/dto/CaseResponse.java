package com.carsharing.support.application.dto;

import com.carsharing.support.domain.enums.CaseStatus;
import com.carsharing.support.domain.enums.CaseTopic;
import com.carsharing.support.domain.enums.EntryAuthor;
import java.time.Instant;
import java.util.UUID;

/**
 * A request as its renter or host sees it. {@code status} {@code ON_HOLD} is shown as open. {@code unread}: support
 * replied after the requester last read the thread. {@code canReply}: not closed. {@code canRate}: solved.
 *
 * @param agentFirstName the agent working it, first name only; {@code null} while nobody took it
 */
public record CaseResponse(UUID id, CaseTopic topic, String subject, CaseStatus status, CaseTripResponse trip,
                           String agentFirstName, String lastPreview, EntryAuthor lastAuthor, Instant lastActivityAt,
                           Instant openedAt, Instant solvedAt, Instant closedAt, long lastSequence,
                           long lastReadSequence, boolean unread, boolean canReply, boolean canRate,
                           SatisfactionResponse satisfaction) {
}
