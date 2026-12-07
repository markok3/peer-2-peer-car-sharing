package com.carsharing.reviews.application.listener;

import com.carsharing.booking.events.BookingCompleted;
import com.carsharing.reviews.application.service.IReviewPeriodService;
import com.carsharing.reviews.domain.model.BookingId;
import com.carsharing.reviews.domain.model.HostId;
import com.carsharing.reviews.domain.model.ListingId;
import com.carsharing.reviews.domain.model.RenterId;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Reacts to Booking's events: a completed trip opens its review period. Cancelled, declined and expired bookings are
 * never reviewed (no trip took place). Idempotent: a redelivered event changes nothing.
 */
@Component("reviewsBookingTripsListener")
@RequiredArgsConstructor
public class BookingTripsListener {

    private final IReviewPeriodService periodService;

    @ApplicationModuleListener
    void on(BookingCompleted event) {
        periodService.tripEnded(new BookingId(event.bookingId()), new ListingId(event.listingId()),
                new RenterId(event.renterId()),
                Objects.isNull(event.hostId()) ? null : new HostId(event.hostId()), event.carName(),
                event.occurredAt());
    }
}
