package com.carsharing.support.application.service.impl;

import com.carsharing.support.application.port.IRequesterDirectory;
import com.carsharing.support.application.port.ITripDirectory;
import com.carsharing.support.application.service.IClaimCaseService;
import com.carsharing.support.domain.enums.ClaimCaseStage;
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
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Opens and moves the case that follows a damage claim. Each event adds at most one line (the line keeps the event's
 * id); the case row is locked while a line is added, like every case entry.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class ClaimCaseServiceImpl implements IClaimCaseService {

    private final SupportCaseRepository cases;
    private final CaseEntryRepository entries;
    private final ITripDirectory trips;
    private final IRequesterDirectory requesters;
    private final SlaPolicy sla;
    private final Clock clock;

    @Override
    public void claimFiled(UUID eventId, UUID claimId, UUID hostId, String hostName, UUID bookingId, String subject,
                           String description) {
        if (cases.existsBySourceEventId(eventId) || cases.findForPostingByClaimId(claimId).isPresent()) {
            return;
        }
        open(eventId, claimId, hostId, hostName, bookingId, subject, description, clock.instant());
    }

    @Override
    public void claimProgressed(UUID eventId, UUID claimId, UUID hostId, UUID bookingId, String subject, String line,
                                ClaimCaseStage stage) {
        if (entries.existsBySourceEventId(eventId)) {
            return;
        }
        Instant now = clock.instant();
        SupportCase supportCase = cases.findForPostingByClaimId(claimId).orElseGet(() -> {
            // Filed before claims had cases, or the filing is still on its way: the case opens now.
            UUID openingEvent = UUID.nameUUIDFromBytes(("claim-case:" + claimId).getBytes(StandardCharsets.UTF_8));
            return open(openingEvent, claimId, hostId, null, bookingId, subject,
                    "A damage claim the host filed earlier. Its history is on the claim's page.", now);
        });
        supportCase.claimProgressed(eventId, CaseEntryId.newId(), line, stage, sla, now).ifPresent(entries::save);
        cases.save(supportCase);
    }

    private SupportCase open(UUID sourceEventId, UUID claimId, UUID hostId, String hostName, UUID bookingId, String subject,
                      String description, Instant now) {
        String name = Optional.ofNullable(hostName).filter(n -> !n.isBlank())
                .or(() -> requesters.nameOf(RequesterKind.HOST, hostId))
                .orElse("host " + hostId);
        Requester host = new Requester(RequesterKind.HOST, hostId, name);
        Optional<Trip> trip = Optional.ofNullable(bookingId).flatMap(trips::tripOf).filter(t -> t.involves(host));
        CaseOpening opening = SupportCase.openForClaim(SupportCaseId.newId(), CaseEntryId.newId(), host, claimId,
                subject, trip, description, sourceEventId, now);
        SupportCase saved = cases.save(opening.supportCase());
        entries.save(opening.firstEntry());
        return saved;
    }
}
