package com.carsharing.renters.domain.enums;

/** Why staff restricted an account: the reason code of the statement of reasons (support v6). */
public enum RestrictionReason {
    FRAUD,
    SAFETY,
    POLICY_BREACH,
    PAYMENT_ABUSE,
    FALSE_IDENTITY,
    /** Claims v3: a damage claim left unpaid after reminders and automatic charges (renters only). */
    UNPAID_CLAIM,
    OTHER
}
