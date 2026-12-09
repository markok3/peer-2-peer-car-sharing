package com.carsharing.reviews.application.service;

import com.carsharing.reviews.domain.enums.Party;
import java.time.Instant;
import java.util.UUID;

/**
 * Keeps the local copies of renters' and hosts' names ({@code ReviewerName}) in step with the account owners' snapshot
 * events. Called only by event listeners; idempotent, the latest snapshot wins.
 */
public interface IReviewerNameService {

    void nameChanged(Party party, UUID accountId, String firstName, String lastName, Instant changedAt);
}
