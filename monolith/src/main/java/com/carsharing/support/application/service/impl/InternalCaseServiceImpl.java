package com.carsharing.support.application.service.impl;

import com.carsharing.support.application.port.IRequesterDirectory;
import com.carsharing.support.application.port.ITripDirectory;
import com.carsharing.support.application.service.IInternalCaseService;
import com.carsharing.support.domain.enums.CaseTopic;
import com.carsharing.support.domain.enums.RequesterKind;
import com.carsharing.support.domain.model.CaseEntryId;
import com.carsharing.support.domain.model.CaseOpening;
import com.carsharing.support.domain.model.Requester;
import com.carsharing.support.domain.model.SlaPolicy;
import com.carsharing.support.domain.model.SupportCase;
import com.carsharing.support.domain.model.SupportCaseId;
import com.carsharing.support.domain.model.Trip;
import com.carsharing.support.domain.repository.CaseEntryRepository;
import com.carsharing.support.domain.repository.SupportCaseRepository;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Opens staff-only cases from other modules' events. Idempotent by the event's id (also a unique index): a
 * redelivered event opens nothing. A trip Booking no longer knows is left out; an account that no longer answers is
 * named by its id, so staff still see the case.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class InternalCaseServiceImpl implements IInternalCaseService {

    private final SupportCaseRepository cases;
    private final CaseEntryRepository entries;
    private final ITripDirectory trips;
    private final IRequesterDirectory requesters;
    private final SlaPolicy sla;
    private final Clock clock;

    @Override
    public void openForEvent(UUID sourceEventId, RequesterKind kind, UUID accountId, CaseTopic topic, String subject,
                             UUID bookingId, String description) {
        if (cases.existsBySourceEventId(sourceEventId)) {
            return;
        }
        String name = requesters.nameOf(kind, accountId).orElse("%s %s".formatted(kind.name().toLowerCase(), accountId));
        Requester requester = new Requester(kind, accountId, name);
        Optional<Trip> trip = Optional.ofNullable(bookingId).flatMap(trips::tripOf).filter(t -> t.involves(requester));
        CaseOpening opening = SupportCase.openInternal(SupportCaseId.newId(), CaseEntryId.newId(), requester, topic,
                subject, trip, description, sourceEventId, sla, clock.instant());
        cases.save(opening.supportCase());
        entries.save(opening.firstEntry());
    }
}
