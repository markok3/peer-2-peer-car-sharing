package com.carsharing.reviews.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * A trip's reviews were published (both sides wrote, or the review period ended with at least one review); they are
 * final now. {@code carRating}: the renter's overall stars for the car and host, {@code null} when the renter wrote
 * none; {@code renterRating}: the host's overall stars for the renter, {@code null} when the host wrote none. Modules
 * that want a local copy of ratings (for example search cards) can keep it from this event and the removal events.
 */
@Externalized("carsharing.reviews.trip-reviews::#{bookingId()}")
public record TripReviewsPublished(UUID eventId, Instant occurredAt, UUID bookingId, UUID listingId, UUID renterId,
                                   UUID hostId, String carName, Integer carRating, Integer renterRating)
        implements DomainEvent {

    public static TripReviewsPublished of(UUID bookingId, UUID listingId, UUID renterId, UUID hostId, String carName,
                                          Integer carRating, Integer renterRating) {
        return new TripReviewsPublished(UUID.randomUUID(), Instant.now(), bookingId, listingId, renterId, hostId,
                carName, carRating, renterRating);
    }
}
