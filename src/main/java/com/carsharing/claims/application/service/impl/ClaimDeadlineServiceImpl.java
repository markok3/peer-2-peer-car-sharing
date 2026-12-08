package com.carsharing.claims.application.service.impl;

import com.carsharing.claims.application.service.IClaimDeadlineService;
import com.carsharing.claims.domain.enums.ClaimStatus;
import com.carsharing.claims.domain.model.ClaimId;
import com.carsharing.claims.domain.model.DamageClaim;
import com.carsharing.claims.domain.repository.DamageClaimRepository;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Sends unanswered claims to review, one claim per transaction ({@link DamageClaim#answerWindowPassed}). */
@Service
@Transactional
@RequiredArgsConstructor
public class ClaimDeadlineServiceImpl implements IClaimDeadlineService {

    private final DamageClaimRepository claims;

    @Override
    @Transactional(readOnly = true)
    public List<ClaimId> unanswered(Instant now) {
        return claims.findByStatusAndAnswerDueAtLessThanEqual(ClaimStatus.FILED, now).stream()
                .map(DamageClaim::getId)
                .toList();
    }

    @Override
    public void answerWindowPassed(ClaimId claimId, Instant now) {
        claims.findForUpdateById(claimId)
                .filter(claim -> claim.answerWindowPassed(now))
                .ifPresent(claims::save);
    }
}
