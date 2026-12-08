package com.carsharing.reviews.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The renter wrote their review of the trip (car and host) for the first time. It stays hidden until published
 * ({@link TripReviewsPublished}). {@code hostHasWritten}: the host had already written theirs, so both are published
 * now; otherwise the host can be nudged to write theirs before {@code closesAt}.
 */
@Externalized("carsharing.reviews.trip-reviews::#{bookingId()}")
public record CarReviewSubmitted(UUID eventId, Instant occurredAt, UUID bookingId, UUID listingId, UUID renterId,
                                 UUID hostId, String carName, String renterName, Instant closesAt,
                                 boolean hostHasWritten) implements DomainEvent {

    public static CarReviewSubmitted of(UUID bookingId, UUID listingId, UUID renterId, UUID hostId, String carName,
                                        String renterName, Instant closesAt, boolean hostHasWritten) {
        return new CarReviewSubmitted(UUID.randomUUID(), Instant.now(), bookingId, listingId, renterId, hostId, carName,
                renterName, closesAt, hostHasWritten);
    }
}
