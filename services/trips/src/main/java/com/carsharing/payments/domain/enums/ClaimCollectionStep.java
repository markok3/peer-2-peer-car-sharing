package com.carsharing.payments.domain.enums;

/** The next thing to do about an unpaid damage claim (claims v3), as {@code ClaimCharge#collectionStep} decides. */
public enum ClaimCollectionStep {
    /** Remind the renter to pay before it is overdue. */
    REMIND,
    /** It is overdue: the renter can't book until they pay. */
    MARK_OVERDUE,
    /** Charge the renter's saved card, as they agreed at checkout. */
    CHARGE_AUTOMATICALLY,
    /** Ask our team to consider suspending the renter. */
    ESCALATE,
    /** The platform pays the host from its protection fund; the renter still owes it. */
    COVER_BY_PLATFORM
}
