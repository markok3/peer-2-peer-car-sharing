package com.carsharing.support.application.service.impl;

import com.carsharing.support.application.service.IRequesterAccountService;
import com.carsharing.support.domain.enums.CaseStatus;
import com.carsharing.support.domain.enums.RequesterAccountState;
import com.carsharing.support.domain.enums.RequesterKind;
import com.carsharing.support.domain.model.CaseEntryId;
import com.carsharing.support.domain.model.RequesterStanding;
import com.carsharing.support.domain.model.StandingId;
import com.carsharing.support.domain.model.SupportCase;
import com.carsharing.support.domain.model.SupportCaseId;
import com.carsharing.support.domain.repository.CaseEntryRepository;
import com.carsharing.support.domain.repository.RequesterStandingRepository;
import com.carsharing.support.domain.repository.SupportCaseRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Keeps Support's copy of each account's standing and notes suspended, terminated, reinstated or closed accounts on
 * their cases; one aggregate per transaction, idempotent.
 */
@Service
@RequiredArgsConstructor
public class RequesterAccountServiceImpl implements IRequesterAccountService {

    private final SupportCaseRepository cases;
    private final CaseEntryRepository entries;
    private final RequesterStandingRepository standings;
    private final Clock clock;

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean standingChanged(RequesterKind kind, UUID accountId, RequesterAccountState state, UUID decidedBy,
                                   Instant appealUntil, Instant at) {
        RequesterStanding standing = standingOf(kind, accountId);
        boolean changed = state == RequesterAccountState.CLOSED ? standing.closed(at)
                : standing.restricted(state, decidedBy, appealUntil, at);
        if (changed) {
            standings.save(standing);
        }
        return changed;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean reinstated(RequesterKind kind, UUID accountId, Instant at) {
        RequesterStanding standing = standingOf(kind, accountId);
        boolean changed = standing.reinstated(at);
        if (changed) {
            standings.save(standing);
        }
        return changed;
    }

    @Override
    @Transactional
    public void contactChanged(RequesterKind kind, UUID accountId, String firstName, String lastName, String email,
                               Instant at) {
        RequesterStanding standing = standingOf(kind, accountId);
        if (standing.contactChanged(firstName, lastName, email, at)) {
            standings.save(standing);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<SupportCaseId> activeCasesOf(RequesterKind kind, UUID accountId) {
        return cases.findByRequester_KindAndRequester_AccountIdAndStatusIn(kind, accountId, CaseStatus.ACTIVE)
                .stream().map(SupportCase::getId).toList();
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void accountChanged(SupportCaseId id, RequesterAccountState state, UUID decidedBy) {
        cases.findForPostingById(id).ifPresent(supportCase -> supportCase
                .requesterAccountChanged(CaseEntryId.newId(), state, decidedBy, clock.instant())
                .ifPresent(line -> {
                    cases.save(supportCase);
                    entries.save(line);
                }));
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void accountReinstated(SupportCaseId id) {
        cases.findForPostingById(id).ifPresent(supportCase -> supportCase
                .requesterReinstated(CaseEntryId.newId(), clock.instant())
                .ifPresent(line -> {
                    cases.save(supportCase);
                    entries.save(line);
                }));
    }

    private RequesterStanding standingOf(RequesterKind kind, UUID accountId) {
        return standings.findById(StandingId.of(kind, accountId))
                .orElseGet(() -> RequesterStanding.of(kind, accountId));
    }
}
