package com.carsharing.balances.domain.enums;

/**
 * Where a host's payout account is, as the provider says: {@code ONBOARDING → READY}, and {@code RESTRICTED} when a
 * ready account can no longer receive money (the provider needs more information). A host without an account has
 * none of these (the API says {@code NOT_STARTED}).
 */
public enum PayoutAccountStatus {
    /** Opened; the host has not finished the provider's onboarding yet. */
    ONBOARDING,
    /** The provider accepts transfers to it. */
    READY,
    /** It was ready, but the provider stopped transfers until the host gives more information. */
    RESTRICTED
}
