package com.carsharing.inspections;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Published language of {@link TripDamages}: plain values only, no domain types.
 *
 * @param stage       {@code CHECK_IN} (found at pick-up, so there before the trip) or {@code CHECK_OUT} (found at return)
 * @param description the renter's note; may be {@code null}
 * @param photos      the damage's photos that Media has processed
 * @param status      {@code ACTIVE} or {@code REPAIRED}
 */
public record TripDamageSnapshot(UUID damageId, UUID bookingId, UUID listingId, String stage, String description,
                                 List<Photo> photos, Instant reportedAt, String status) {

    public TripDamageSnapshot {
        photos = List.copyOf(photos);
    }

    /** A processed photo: its permanent public thumbnail and large URLs. */
    public record Photo(String thumbnailUrl, String largeUrl) {
    }
}
