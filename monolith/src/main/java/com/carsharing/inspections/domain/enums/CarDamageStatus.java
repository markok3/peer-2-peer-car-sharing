package com.carsharing.inspections.domain.enums;

/** A damage in a car's register is known (still on the car, as far as anyone knows) until the host repairs it. */
public enum CarDamageStatus {
    ACTIVE,
    /** The host fixed it. Kept in the register (never deleted), no longer shown as known damage. */
    REPAIRED
}
