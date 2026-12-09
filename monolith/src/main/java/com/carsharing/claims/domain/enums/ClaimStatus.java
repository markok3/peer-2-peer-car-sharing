package com.carsharing.claims.domain.enums;

/**
 * Where a damage claim stands. FILED waits for the renter; ACCEPTED (the renter agreed) and the three decisions are
 * final; IN_REVIEW waits for our team; WITHDRAWN: the host took the claim back before a decision.
 */
public enum ClaimStatus {
    FILED,
    ACCEPTED,
    IN_REVIEW,
    APPROVED,
    PARTLY_APPROVED,
    DENIED,
    WITHDRAWN
}
