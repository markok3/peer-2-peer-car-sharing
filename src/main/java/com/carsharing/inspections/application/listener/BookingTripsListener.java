package com.carsharing.inspections.application.listener;

import com.carsharing.booking.events.BookingCancelled;
import com.carsharing.booking.events.BookingCompleted;
import com.carsharing.booking.events.BookingConfirmed;
import com.carsharing.booking.events.EarlyReturnAccepted;
import com.carsharing.booking.events.EarlyReturnMissed;
import com.carsharing.booking.events.TripStarted;
import com.carsharing.inspections.application.service.ITripCopyService;
import com.carsharing.inspections.application.service.ITripCopyService.TripFacts;
import com.carsharing.inspections.domain.model.BookingId;
import com.carsharing.inspections.domain.model.HostId;
import com.carsharing.inspections.domain.model.ListingId;
import com.carsharing.inspections.domain.model.RenterId;
import java.time.LocalDate;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Keeps Trip inspections' local copy of booked trips from Booking's published events (context map decisions v1:
 * Booking is upstream, so Inspections listens and never asks back). {@code BookingCompleted} carries no dates; it only
 * closes a copy that already exists.
 */
@Component
@RequiredArgsConstructor
public class BookingTripsListener {

    private final ITripCopyService tripCopies;

    @ApplicationModuleListener
    void on(BookingConfirmed event) {
        tripCopies.confirmed(facts(event.bookingId(), event.listingId(), event.renterId(), event.hostId(),
                event.startDate(), event.endDate()), event.delivery());
    }

    @ApplicationModuleListener
    void on(TripStarted event) {
        tripCopies.started(facts(event.bookingId(), event.listingId(), event.renterId(), event.hostId(),
                event.startDate(), event.endDate()));
    }

    @ApplicationModuleListener
    void on(EarlyReturnAccepted event) {
        tripCopies.returnsEarly(facts(event.bookingId(), event.listingId(), event.renterId(), event.hostId(),
                event.startDate(), event.bookedReturnDate()), event.returnDate());
    }

    @ApplicationModuleListener
    void on(EarlyReturnMissed event) {
        tripCopies.earlyReturnMissed(facts(event.bookingId(), event.listingId(), event.renterId(), event.hostId(),
                event.startDate(), event.bookedReturnDate()));
    }

    @ApplicationModuleListener
    void on(BookingCancelled event) {
        tripCopies.cancelled(facts(event.bookingId(), event.listingId(), event.renterId(), event.hostId(),
                event.startDate(), event.endDate()));
    }

    @ApplicationModuleListener
    void on(BookingCompleted event) {
        tripCopies.ended(new BookingId(event.bookingId()));
    }

    private static TripFacts facts(UUID bookingId, UUID listingId, UUID renterId, UUID hostId, LocalDate startDate,
                                   LocalDate endDate) {
        return new TripFacts(new BookingId(bookingId), new ListingId(listingId), new RenterId(renterId),
                new HostId(hostId), startDate, endDate);
    }
}
