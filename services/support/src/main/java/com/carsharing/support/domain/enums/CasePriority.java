package com.carsharing.support.domain.enums;

/** How fast support answers; each has its own reply targets ({@code SlaPolicy}). */
public enum CasePriority {
    URGENT,
    HIGH,
    NORMAL,
    LOW;

    /** Needs a faster answer than {@code other}. */
    public boolean isMoreUrgentThan(CasePriority other) {
        return ordinal() < other.ordinal();
    }
}
