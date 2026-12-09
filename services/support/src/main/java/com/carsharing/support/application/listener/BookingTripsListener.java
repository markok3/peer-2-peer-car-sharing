package com.carsharing.support.application.listener;

import com.carsharing.booking.events.BookingCancelled;
import com.carsharing.booking.events.BookingCompleted;
import com.carsharing.booking.events.BookingConfirmed;
import com.carsharing.booking.events.BookingDeclined;
import com.carsharing.booking.events.BookingRequestExpired;
import com.carsharing.booking.events.BookingRequested;
import com.carsharing.booking.events.TripEndedEarly;
import com.carsharing.booking.events.TripStarted;
import com.carsharing.support.application.service.ITripCopyService;
import com.carsharing.support.domain.enums.KnownTripStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Keeps Support's copy of each booked trip from Booking's events (migration step 7, D4), so cases about a trip and
 * the housekeeping job never ask Booking. Idempotent: a redelivered event changes nothing.
 */
@Component("supportBookingTripsListener")
@RequiredArgsConstructor
public class BookingTripsListener {

    private final ITripCopyService trips;

    @ApplicationModuleListener
    void on(BookingRequested e) {
        trips.heard(e.bookingId(), e.renterId(), e.hostId(), e.carName(), e.startDate(), e.endDate(),
                KnownTripStatus.REQUESTED);
    }

    @ApplicationModuleListener
    void on(BookingConfirmed e) {
        trips.heard(e.bookingId(), e.renterId(), e.hostId(), e.carName(), e.startDate(), e.endDate(),
                KnownTripStatus.CONFIRMED);
    }

    @ApplicationModuleListener
    void on(BookingDeclined e) {
        trips.heard(e.bookingId(), e.renterId(), e.hostId(), e.carName(), e.startDate(), e.endDate(),
                KnownTripStatus.DECLINED);
    }

    @ApplicationModuleListener
    void on(BookingRequestExpired e) {
        trips.heard(e.bookingId(), e.renterId(), e.hostId(), e.carName(), e.startDate(), e.endDate(),
                KnownTripStatus.EXPIRED);
    }

    @ApplicationModuleListener
    void on(TripStarted e) {
        trips.heard(e.bookingId(), e.renterId(), e.hostId(), e.carName(), e.startDate(), e.endDate(),
                KnownTripStatus.IN_PROGRESS);
    }

    @ApplicationModuleListener
    void on(BookingCancelled e) {
        trips.heard(e.bookingId(), e.renterId(), e.hostId(), e.carName(), e.startDate(), e.endDate(),
                KnownTripStatus.CANCELLED);
    }

    @ApplicationModuleListener
    void on(TripEndedEarly e) {
        trips.endedEarly(e.bookingId(), e.renterId(), e.hostId(), e.carName(), e.startDate(), e.returnDate());
    }

    @ApplicationModuleListener
    void on(BookingCompleted e) {
        trips.completed(e.bookingId());
    }
}
