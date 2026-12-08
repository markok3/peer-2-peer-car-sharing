package com.carsharing.hosts.domain.enums;

/** Why staff restricted an account: the reason code of the statement of reasons (support v6). */
public enum RestrictionReason {
    FRAUD,
    SAFETY,
    POLICY_BREACH,
    PAYMENT_ABUSE,
    FALSE_IDENTITY,
    OTHER
}
