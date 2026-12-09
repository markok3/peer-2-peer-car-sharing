package com.carsharing.claims.application.service;

import com.carsharing.claims.domain.model.ClaimId;
import java.time.Instant;
import java.util.List;

/** Sends claims the renter didn't answer in time to our team ({@code ClaimDeadlineJob}). */
public interface IClaimDeadlineService {

    List<ClaimId> unanswered(Instant now);

    /** In its own transaction; does nothing when the claim no longer waits for the renter. */
    void answerWindowPassed(ClaimId claimId, Instant now);
}
