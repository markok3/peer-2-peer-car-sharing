package com.carsharing.support.domain.enums;

/** Where a damage claim stands, as the support case that follows it needs to know (claims v2). */
public enum ClaimCaseStage {
    /** Nothing for staff to do: the renter may still answer, or the renter still has to pay. The case is on hold. */
    WAITING,
    /** The renter disputed or didn't answer: staff decide the claim. The case is open and its reply clock runs. */
    NEEDS_DECISION,
    /** Paid, denied or withdrawn: nothing left to do. The case is solved. */
    SETTLED,
    /** Claims v3: a note for the record (a reminder, an automatic charge that failed); the case stays as it is. */
    UNCHANGED
}
