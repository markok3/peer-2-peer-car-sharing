package com.carsharing.reviews.application.listener;

import com.carsharing.booking.events.BookingCancelled;
import com.carsharing.booking.events.BookingCompleted;
import com.carsharing.booking.events.BookingConfirmed;
import com.carsharing.booking.events.BookingRequested;
import com.carsharing.booking.events.TripEndedEarly;
import com.carsharing.reviews.application.service.ITripCopyService;
import com.carsharing.reviews.application.service.ITripCopyService.TripFacts;
import com.carsharing.reviews.domain.model.BookingId;
import com.carsharing.reviews.domain.model.HostId;
import com.carsharing.reviews.domain.model.ListingId;
import com.carsharing.reviews.domain.model.RenterId;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Keeps Reviews' copy of each booked trip from Booking's events (migration step 6, D4), so Reviews never asks Booking:
 * who the trip belongs to (a host reads a renter's reviews only for their own booking, a request included), its return
 * day and whether it was completed. Idempotent: a redelivered event changes nothing.
 */
@Component("reviewsBookingTripCopyListener")
@RequiredArgsConstructor
public class BookingTripCopyListener {

    private final ITripCopyService trips;

    @ApplicationModuleListener
    void on(BookingRequested event) {
        trips.booked(facts(event.bookingId(), event.listingId(), event.renterId(), event.hostId(), event.carName()),
                event.endDate());
    }

    @ApplicationModuleListener
    void on(BookingConfirmed event) {
        trips.booked(facts(event.bookingId(), event.listingId(), event.renterId(), event.hostId(), event.carName()),
                event.endDate());
    }

    @ApplicationModuleListener
    void on(TripEndedEarly event) {
        trips.endedEarly(facts(event.bookingId(), event.listingId(), event.renterId(), event.hostId(),
                event.carName()), event.returnDate());
    }

    @ApplicationModuleListener
    void on(BookingCancelled event) {
        trips.cancelled(facts(event.bookingId(), event.listingId(), event.renterId(), event.hostId(),
                event.carName()), event.endDate());
    }

    @ApplicationModuleListener
    void on(BookingCompleted event) {
        if (Objects.nonNull(event.hostId())) {
            trips.completed(facts(event.bookingId(), event.listingId(), event.renterId(), event.hostId(),
                    event.carName()));
        }
    }

    private static TripFacts facts(UUID bookingId, UUID listingId, UUID renterId, UUID hostId, String carName) {
        return new TripFacts(new BookingId(bookingId), new ListingId(listingId), new RenterId(renterId),
                new HostId(hostId), carName);
    }
}
