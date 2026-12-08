package com.carsharing.reviews.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The host wrote their review of the renter for the first time. It stays hidden until published
 * ({@link TripReviewsPublished}). {@code renterHasWritten}: the renter had already written theirs, so both are
 * published now; otherwise the renter can be nudged to write theirs before {@code closesAt}.
 */
@Externalized("carsharing.reviews.trip-reviews::#{bookingId()}")
public record RenterReviewSubmitted(UUID eventId, Instant occurredAt, UUID bookingId, UUID listingId, UUID renterId,
                                    UUID hostId, String carName, String hostName, Instant closesAt,
                                    boolean renterHasWritten) implements DomainEvent {

    public static RenterReviewSubmitted of(UUID bookingId, UUID listingId, UUID renterId, UUID hostId, String carName,
                                           String hostName, Instant closesAt, boolean renterHasWritten) {
        return new RenterReviewSubmitted(UUID.randomUUID(), Instant.now(), bookingId, listingId, renterId, hostId,
                carName, hostName, closesAt, renterHasWritten);
    }
}
