package com.carsharing.inspections.domain.enums;

/** What a photo of an inspection shows (eight required photos plus any damage photos). Every slot holds one photo, except {@code DAMAGE}, which holds several. */
public enum PhotoSlot {
    FRONT("front"),
    LEFT("left side"),
    BACK("back"),
    RIGHT("right side"),
    INTERIOR_FRONT("front seats"),
    INTERIOR_BACK("back seats"),
    TRUNK("trunk"),
    DASHBOARD("dashboard"),
    DAMAGE("damage"),
    /** Delivery v1: where the renter left a delivered car, at check-out. */
    PARKING("photo of where you left the car");

    private final String label;

    PhotoSlot(String label) {
        this.label = label;
    }

    /** How the renter is told about a missing photo ("the back"). */
    public String label() {
        return label;
    }

    /** One photo per slot; damage photos are attached with the damage report. */
    public boolean isSinglePhoto() {
        return this != DAMAGE;
    }
}
