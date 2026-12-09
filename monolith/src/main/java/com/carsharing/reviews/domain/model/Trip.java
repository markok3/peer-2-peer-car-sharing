package com.carsharing.reviews.domain.model;

import com.carsharing.shared.domain.ForbiddenOperationException;
import com.carsharing.shared.domain.Guard;
import java.time.LocalDate;

/**
 * Reviews' view of a booked trip, read from its copy {@link BookedTrip} (not persisted itself). Used to open the review period of
 * a trip that ended before Reviews existed, and to check that a host asking for a renter's reviews hosts that renter.
 *
 * @param endDate the return day
 * @param ended   the trip is completed (the renter returned the car)
 * @param carName the car as the renter booked it; may be {@code null} on old bookings
 */
public record Trip(BookingId bookingId, ListingId listingId, RenterId renterId, HostId hostId, LocalDate endDate,
                   boolean ended, String carName) {

    public Trip {
        Guard.notNull(bookingId, "bookingId");
        Guard.notNull(listingId, "listingId");
        Guard.notNull(renterId, "renterId");
        Guard.notNull(hostId, "hostId");
        Guard.notNull(endDate, "endDate");
    }

    /**
     * A host sees a renter's reviews only when that renter asks to book, or booked, one of the host's cars (as on
     * Airbnb): the host must be this trip's host.
     */
    public void ensureHostedBy(HostId host) {
        if (!hostId.equals(host)) {
            throw new ForbiddenOperationException("Only the host of booking %s can read its renter's reviews"
                    .formatted(bookingId));
        }
    }
}
