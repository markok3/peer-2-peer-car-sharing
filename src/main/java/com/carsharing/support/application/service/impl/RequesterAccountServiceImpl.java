package com.carsharing.support.application.service.impl;

import com.carsharing.support.application.service.IRequesterAccountService;
import com.carsharing.support.domain.enums.CaseStatus;
import com.carsharing.support.domain.enums.RequesterAccountState;
import com.carsharing.support.domain.enums.RequesterKind;
import com.carsharing.support.domain.model.CaseEntryId;
import com.carsharing.support.domain.model.SupportCase;
import com.carsharing.support.domain.model.SupportCaseId;
import com.carsharing.support.domain.repository.CaseEntryRepository;
import com.carsharing.support.domain.repository.SupportCaseRepository;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Notes a suspended or closed account on its cases; one case per transaction, idempotent. */
@Service
@RequiredArgsConstructor
public class RequesterAccountServiceImpl implements IRequesterAccountService {

    private final SupportCaseRepository cases;
    private final CaseEntryRepository entries;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public List<SupportCaseId> activeCasesOf(RequesterKind kind, UUID accountId) {
        return cases.findByRequester_KindAndRequester_AccountIdAndStatusIn(kind, accountId, CaseStatus.ACTIVE)
                .stream().map(SupportCase::getId).toList();
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void accountChanged(SupportCaseId id, RequesterAccountState state) {
        cases.findForPostingById(id).ifPresent(supportCase -> supportCase
                .requesterAccountChanged(CaseEntryId.newId(), state, clock.instant())
                .ifPresent(line -> {
                    cases.save(supportCase);
                    entries.save(line);
                }));
    }
}
