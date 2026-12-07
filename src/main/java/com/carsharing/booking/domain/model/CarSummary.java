package com.carsharing.booking.domain.model;

import jakarta.persistence.Embeddable;
import java.util.Objects;

/**
 * Booking's local copy of what a trip shows about the car: its name, cover thumbnail, city and pick-up spot (the
 * address, the host's pin and how to find the car there). Filled from Listing's events and copied onto each booking
 * when it is placed, so a trip keeps the car as it was.
 *
 * @param thumbnailUrl       {@code null} when the car has no processed photo
 * @param pickupLatitude     the host's pin; {@code null} on copies from before map location v1
 * @param pickupLongitude    the host's pin; {@code null} on copies from before map location v1
 * @param pickupInstructions {@code null} when the host gave none
 */
@Embeddable
public record CarSummary(String carName, String thumbnailUrl, String city, String pickupAddress,
                         Double pickupLatitude, Double pickupLongitude, String pickupInstructions) {

    /** Whether the copy has the host's pin (copies made before map location v1 have only the address). */
    public boolean hasPickupPoint() {
        return Objects.nonNull(pickupLatitude) && Objects.nonNull(pickupLongitude);
    }
}
