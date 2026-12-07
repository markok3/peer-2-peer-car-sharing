package com.carsharing.inspections.domain.model;

import java.util.List;
import java.util.UUID;

/**
 * What the renter tells about one new damage in the damage step: its photos (Media image ids) and an optional note.
 * Checked by {@link TripInspection#reportDamage}, which turns it into a {@link NewDamage}.
 */
public record DamageNote(String description, List<UUID> imageIds) {
}
