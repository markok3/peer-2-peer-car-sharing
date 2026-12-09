package com.carsharing.reviews.application.service;

import com.carsharing.reviews.domain.model.BookingId;
import com.carsharing.reviews.domain.model.HostId;
import com.carsharing.reviews.domain.model.ListingId;
import com.carsharing.reviews.domain.model.RenterId;
import java.time.Instant;
import java.util.List;

/** Opens and closes review periods; used by Booking's events and the period job, so it takes domain values. */
public interface IReviewPeriodService {

    /**
     * A trip ended: open its review period, which closes {@code app.reviews.period} after {@code endedAt}. Idempotent.
     * {@code hostId} is {@code null} on events from before booking plan v5; the trip is then asked from Booking.
     */
    void tripEnded(BookingId bookingId, ListingId listingId, RenterId renterId, HostId hostId, String carName,
                   Instant endedAt);

    /** Open periods that have ended by {@code now}. */
    List<BookingId> endedPeriods(Instant now);

    /** Closes one ended period and publishes what was written; in its own transaction. */
    void closePeriod(BookingId bookingId, Instant now);
}
