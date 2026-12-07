package com.carsharing.support.application.service.impl;

import com.carsharing.support.application.config.SupportProperties;
import com.carsharing.support.application.service.ICaseHousekeepingService;
import com.carsharing.support.domain.enums.CaseStatus;
import com.carsharing.support.domain.model.SupportCase;
import com.carsharing.support.domain.model.SupportCaseId;
import com.carsharing.support.domain.repository.SupportCaseRepository;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Solves cases the requester left unanswered and closes cases solved long ago, one case per transaction. */
@Service
@Transactional
@RequiredArgsConstructor
public class CaseHousekeepingServiceImpl implements ICaseHousekeepingService {

    private final SupportCaseRepository cases;
    private final SupportProperties properties;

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
