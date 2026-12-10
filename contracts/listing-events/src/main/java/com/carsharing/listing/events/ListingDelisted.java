package com.carsharing.listing.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * A listing was taken off the market: no new bookings can be made.
 * <p>
 * {@code cause} says who took it off (car removal v1): {@link #BY_HOST} (the host delisted the car: Booking cancels its
 * upcoming confirmed trips as the host's cancellation), {@link #BY_STAFF} (our team removed it: Booking cancels them
 * on {@link ListingRemoved}) or {@link #HOST_ACCOUNT_ENDED} (the host's account was suspended, terminated or closed:
 * the account's own events decide what happens to its trips). Events published before car removal v1 carry no cause
 * ({@code null}): only the calendar closes.
 */
@Externalized("carsharing.listing.listings::#{listingId()}")
public record ListingDelisted(UUID eventId, Instant occurredAt, UUID listingId, String cause) implements DomainEvent {

    public static final String BY_HOST = "HOST";
    public static final String BY_STAFF = "STAFF";
    public static final String HOST_ACCOUNT_ENDED = "HOST_ACCOUNT_ENDED";

    public static ListingDelisted of(UUID listingId, String cause) {
        return new ListingDelisted(UUID.randomUUID(), Instant.now(), listingId, cause);
    }

    /** Whether the host took the car off the market themselves. */
    public boolean byHost() {
        return BY_HOST.equals(cause);
    }
}
