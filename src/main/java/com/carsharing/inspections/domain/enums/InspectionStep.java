package com.carsharing.inspections.domain.enums;

import java.util.Set;

/** The steps of an inspection, in the order the renter walks through them. */
public enum InspectionStep {
    /** The four sides of the car. */
    EXTERIOR(Set.of(PhotoSlot.FRONT, PhotoSlot.LEFT, PhotoSlot.BACK, PhotoSlot.RIGHT)),
    /** Front seats, back seats and the trunk. */
    INTERIOR(Set.of(PhotoSlot.INTERIOR_FRONT, PhotoSlot.INTERIOR_BACK, PhotoSlot.TRUNK)),
    /** The dashboard photo with the odometer reading and fuel level. */
    DASHBOARD(Set.of(PhotoSlot.DASHBOARD)),
    /** Damage found (with photos and an optional note) or none. */
    DAMAGE(Set.of());

    private final Set<PhotoSlot> requiredSlots;

    InspectionStep(Set<PhotoSlot> requiredSlots) {
        this.requiredSlots = requiredSlots;
    }

    public Set<PhotoSlot> requiredSlots() {
        return requiredSlots;
    }
}
