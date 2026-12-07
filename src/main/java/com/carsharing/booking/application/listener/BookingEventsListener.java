package com.carsharing.booking.application.listener;

import com.carsharing.booking.application.service.ICarCalendarService;
import com.carsharing.booking.domain.model.BookingId;
import com.carsharing.booking.domain.model.ListingId;
import com.carsharing.booking.events.BookingCancelled;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Reacts to Booking's own events, so that one use case changes one aggregate per transaction: cancelling a booking
 * changes only the {@code Booking}; this listener then frees its dates on the car's calendar in a transaction of its
 * own. Until it runs (normally milliseconds after the commit) the dates still count as taken, which is the safe side.
 */
@Component
@RequiredArgsConstructor
public class BookingEventsListener {

    private final ICarCalendarService calendarService;

    @ApplicationModuleListener
    void on(BookingCancelled event) {
        calendarService.bookingCancelled(new ListingId(event.listingId()), new BookingId(event.bookingId()));
    }
}
