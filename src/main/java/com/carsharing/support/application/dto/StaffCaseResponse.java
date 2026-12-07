package com.carsharing.support.application.dto;

import com.carsharing.support.domain.enums.CaseOrigin;
import com.carsharing.support.domain.enums.CasePriority;
import com.carsharing.support.domain.enums.CaseStatus;
import com.carsharing.support.domain.enums.CaseTopic;
import com.carsharing.support.domain.enums.EntryAuthor;
import com.carsharing.support.domain.enums.RequesterKind;
import java.time.Instant;
import java.util.UUID;

/**
 * A case in the staff console. {@code trip}: as Booking reports it now ({@code tripAsOpened} if Booking no longer
 * knows it). {@code requesterRead}: the requester has read support's latest reply.
 */
public record StaffCaseResponse(UUID id, RequesterKind requesterKind, UUID requesterId, String requesterName,
                                CaseTopic topic, String subject, CasePriority priority, CaseStatus status,
                                CaseOrigin origin, boolean internal, UUID assigneeId, String assigneeName,
                                CaseTripResponse trip, CaseTripResponse tripAsOpened, String lastPreview,
                                EntryAuthor lastAuthor, Instant lastActivityAt, Instant openedAt,
                                Instant awaitingReplySince, Instant replyDueAt, boolean breached,
                                Instant firstRepliedAt, Instant solvedAt, Instant closedAt, long lastSequence,
                                boolean requesterRead, SatisfactionResponse satisfaction) {
}
