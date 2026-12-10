package com.carsharing.booking.application.service;

import com.carsharing.booking.application.dto.TripUnderWayResponse;
import com.carsharing.booking.domain.model.BookingId;
import com.carsharing.booking.domain.model.ListingId;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * A car leaving the platform (car removal v1). Answers Listing whether the car is on a trip (Listing refuses to take it
 * off while it is) and cancels its upcoming confirmed trips once it's gone: as the host's cancellations when the host
 * delisted it, by our team when staff removed it. Everything goes back to the renters (Payments, on
 * {@code BookingCancelled}). Open requests are left to expire: the closed calendar can't take them. Each booking is
 * cancelled in its own transaction (one aggregate per transaction); everything is idempotent.
 */
public interface IRemovedCarService {

    /** Whether a renter has the car on a started trip right now. */
    TripUnderWayResponse tripUnderWay(UUID listingId);

    /** The car's confirmed trips that haven't started. */
    List<BookingId> upcomingTripsOf(ListingId listingId);

    /** Cancels one trip because its host delisted the car, if it is still confirmed. */
    void cancelBecauseCarDelisted(BookingId id, Instant now);

    /** Cancels one trip because our team removed the car, if it is still confirmed. */
    void cancelBecauseCarRemoved(BookingId id, UUID staffId, Instant now);
}
