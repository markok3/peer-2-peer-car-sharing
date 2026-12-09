package com.carsharing.support.application.service.impl;

import com.carsharing.support.application.config.SupportProperties;
import com.carsharing.support.application.port.ITripDirectory;
import com.carsharing.support.application.service.ICaseHousekeepingService;
import com.carsharing.support.domain.enums.CaseStatus;
import com.carsharing.support.domain.model.CaseEntryId;
import com.carsharing.support.domain.model.SlaPolicy;
import com.carsharing.support.domain.model.SupportCase;
import com.carsharing.support.domain.model.SupportCaseId;
import com.carsharing.support.domain.repository.CaseEntryRepository;
import com.carsharing.support.domain.repository.SupportCaseRepository;
import com.carsharing.support.domain.repository.SupportCaseSpecifications;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Raises trip cases' priority as the trip day nears, reports late replies, solves cases the requester left unanswered
 * and closes cases solved long ago, one case per transaction.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class CaseHousekeepingServiceImpl implements ICaseHousekeepingService {

    private final SupportCaseRepository cases;
    private final CaseEntryRepository entries;
    private final ITripDirectory trips;
    private final SlaPolicy sla;
    private final SupportProperties properties;

    @Override
    @Transactional(readOnly = true)
    public List<SupportCaseId> tripCasesToRecheck(Instant now) {
        LocalDate today = LocalDate.ofInstant(now, properties.zone());
        return cases.findAll(SupportCaseSpecifications.statusIn(CaseStatus.ACTIVE)
                        .and(SupportCaseSpecifications.tripPriorityMayRise(today, today.plusDays(1))))
                .stream().map(SupportCase::getId).toList();
    }

    @Override
    public void recheckTripPriority(SupportCaseId id, Instant now) {
        LocalDate today = LocalDate.ofInstant(now, properties.zone());
        cases.findForPostingById(id).ifPresent(supportCase -> supportCase.trip()
                .flatMap(copy -> trips.tripOf(copy.bookingId()))
                .flatMap(current -> supportCase.raisePriorityForTrip(CaseEntryId.newId(), current, sla, today, now))
                .ifPresent(line -> {
                    cases.save(supportCase);
                    entries.save(line);
                }));
    }

    @Override
    @Transactional(readOnly = true)
    public List<SupportCaseId> overdue(Instant now) {
        return cases.findAll(SupportCaseSpecifications.statusIn(CaseStatus.ACTIVE)
                        .and(SupportCaseSpecifications.priorityIn(SupportCase.OVERDUE_REPORTED))
                        .and(SupportCaseSpecifications.replyDueBefore(now))
                        .and(SupportCaseSpecifications.overdueNotYetReported()))
                .stream().map(SupportCase::getId).toList();
    }

    @Override
    public void reportOverdue(SupportCaseId id, Instant now) {
        cases.findById(id).ifPresent(supportCase -> {
            if (supportCase.reportOverdue(now)) {
                cases.save(supportCase);
            }
        });
    }

    @Override
    @Transactional(readOnly = true)
    public List<SupportCaseId> waitingTooLong(Instant now) {
        return cases.findByStatusAndStatusChangedAtBefore(CaseStatus.PENDING, now.minus(properties.solvePendingAfter()))
                .stream().map(SupportCase::getId).toList();
    }

    @Override
    public void solveUnanswered(SupportCaseId id, Instant now) {
        cases.findById(id).ifPresent(supportCase -> {
            if (supportCase.autoSolveIfWaitingSince(now.minus(properties.solvePendingAfter()), now)) {
                cases.save(supportCase);
            }
        });
    }

    @Override
    @Transactional(readOnly = true)
    public List<SupportCaseId> solvedLongAgo(Instant now) {
        return cases.findByStatusAndSolvedAtBefore(CaseStatus.SOLVED, now.minus(properties.closeSolvedAfter()))
                .stream().map(SupportCase::getId).toList();
    }

    @Override
    public void close(SupportCaseId id, Instant now) {
        cases.findById(id).ifPresent(supportCase -> {
            if (supportCase.closeIfSolvedSince(now.minus(properties.closeSolvedAfter()), now)) {
                cases.save(supportCase);
            }
        });
    }
}
