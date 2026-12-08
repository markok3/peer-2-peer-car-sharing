package com.carsharing.support.application.dto;

import com.carsharing.support.domain.enums.CaseOrigin;
import com.carsharing.support.domain.enums.CasePriority;
import com.carsharing.support.domain.enums.CaseStatus;
import com.carsharing.support.domain.enums.CaseTopic;
import com.carsharing.support.domain.enums.EntryAuthor;
import com.carsharing.support.domain.enums.RequesterAccountState;
import com.carsharing.support.domain.enums.RequesterKind;
import java.time.Instant;
import java.util.UUID;

/**
 * A case in the staff console. {@code trip}: as Booking reports it now ({@code tripAsOpened} if Booking no longer
 * knows it). {@code requesterRead}: the requester has read support's latest reply. {@code requesterAccountState}:
 * {@code SUSPENDED}, {@code TERMINATED} or {@code CLOSED} as the account's owner reported it, {@code null} while the
 * account is usable. {@code restrictedBy}: the staff member who suspended or terminated the requester; that agent can't
 * reply to or take an appeal (support v6). {@code claimId}: the damage claim this internal case follows (claims v2).
 */
public record StaffCaseResponse(UUID id, RequesterKind requesterKind, UUID requesterId, String requesterName,
                                RequesterAccountState requesterAccountState, UUID restrictedBy,
                                CaseTopic topic, String subject, CasePriority priority, CaseStatus status,
                                CaseOrigin origin, boolean internal, UUID assigneeId, String assigneeName,
                                CaseTripResponse trip, CaseTripResponse tripAsOpened,
                                CaseListingResponse listing, String lastPreview,
                                EntryAuthor lastAuthor, Instant lastActivityAt, Instant openedAt,
                                Instant awaitingReplySince, Instant replyDueAt, boolean breached,
                                Instant firstRepliedAt, Instant solvedAt, Instant closedAt, long lastSequence,
                                boolean requesterRead, SatisfactionResponse satisfaction, UUID claimId) {
}
