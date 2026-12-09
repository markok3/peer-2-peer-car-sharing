package com.carsharing.renters.domain.enums;

/**
 * What the ID verification provider decided about a check, translated into Renters' language.
 */
public enum LicenseCheckOutcome {
    /** The document and the selfie are genuine and belong to the renter. */
    APPROVED,
    /** The provider's own reviewers need more time. */
    IN_REVIEW,
    /** Declined, new photos needed, expired or abandoned: the renter checks again. */
    RETRY
}
