package com.carsharing.booking.application.service;

import com.carsharing.booking.domain.model.BookingId;
import com.carsharing.booking.domain.model.ListingId;
import com.carsharing.shared.domain.DateRange;
import java.time.Instant;
import java.util.List;

/**
 * Ends requests the host can no longer accept, for the expiry job and Booking's own listeners. Each request is
 * changed in its own transaction (one aggregate per transaction); everything is idempotent.
 */
public interface IBookingRequestService {

    /** Requests past their deadline. */
    List<BookingId> overdueRequests(Instant now);

    /** Expires one request if it is still open and overdue. */
    void expire(BookingId id, Instant now);

    /** Open requests of a car that ask for some of these days. */
    List<BookingId> requestsOverlapping(ListingId listingId, DateRange period);

    /** Declines one request because its dates were taken, if it is still open. */
    void declineBecauseDatesTaken(BookingId id);
}
