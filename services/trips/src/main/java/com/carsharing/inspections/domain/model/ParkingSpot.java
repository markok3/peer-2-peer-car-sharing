package com.carsharing.inspections.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.util.Objects;

/**
 * Delivery v1: where the renter left a delivered car at the end of the trip (the pin they confirmed on the map, from
 * their phone's position) and a note for the host ("level -2, spot 41"). The photo of the spot is the inspection's
 * {@code PARKING} photo.
 */
@Embeddable
public record ParkingSpot(
        @Column(name = "parking_latitude") Double latitude,
        @Column(name = "parking_longitude") Double longitude,
        @Column(name = "parking_note") String note
) {

    public static final int MAX_NOTE = 500;

    public ParkingSpot {
        Guard.notNull(latitude, "latitude");
        Guard.notNull(longitude, "longitude");
        Guard.isTrue(latitude >= -90 && latitude <= 90, "latitude must be between -90 and 90");
        Guard.isTrue(longitude >= -180 && longitude <= 180, "longitude must be between -180 and 180");
        note = Objects.isNull(note) || note.isBlank() ? null : note.strip();
        Guard.isTrue(Objects.isNull(note) || note.length() <= MAX_NOTE,
                "the note must be at most " + MAX_NOTE + " characters");
    }
}
