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

/** A case in a staff queue. {@code breached}: support's reply is late ({@code replyDueAt} passed). */
public record StaffCaseSummaryResponse(UUID id, RequesterKind requesterKind, UUID requesterId, String requesterName,
                                       RequesterAccountState requesterAccountState,
                                       CaseTopic topic, String subject, CasePriority priority, CaseStatus status,
                                       CaseOrigin origin, boolean internal, UUID assigneeId, String assigneeName,
                                       UUID bookingId, UUID listingId, String listingCarName,
                                       String lastPreview, EntryAuthor lastAuthor,
                                       Instant lastActivityAt, Instant openedAt, Instant replyDueAt,
                                       boolean breached, Integer satisfactionRating, UUID claimId) {
}
