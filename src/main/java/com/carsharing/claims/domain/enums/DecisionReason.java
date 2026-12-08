package com.carsharing.claims.domain.enums;

/** Why our team decided a claim the way it did (shown to both sides with the team's note). */
public enum DecisionReason {
    /** The evidence shows the trip caused the damage. */
    DAMAGE_CONFIRMED,
    /** The damage was there before the trip (the check-in shows it, or an earlier report). */
    PRE_EXISTING_DAMAGE,
    /** The photos and inspections don't show the damage or when it happened. */
    NOT_ENOUGH_EVIDENCE,
    /** Normal wear and tear, which hosts carry. */
    WEAR_AND_TEAR,
    /** The damage is real but the estimate is higher than a fair repair. */
    ESTIMATE_TOO_HIGH,
    OTHER
}
