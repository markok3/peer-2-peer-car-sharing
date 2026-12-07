package com.carsharing.balances.application.listener;

import com.carsharing.balances.application.service.IHostEarningService;
import com.carsharing.booking.events.BookingCancelled;
import com.carsharing.booking.events.BookingCompleted;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * The trip ended, or the booking was cancelled (a late cancellation still pays the host for the first day): the
 * dispute window of the host's earning starts. Bookings without a charged payment have no earning and are skipped.
 */
@Component
@RequiredArgsConstructor
public class BookingBalancesListener {

    private final IHostEarningService hostEarnings;

    @ApplicationModuleListener
    void on(BookingCompleted event) {
        hostEarnings.bookingSettled(event.bookingId(), event.occurredAt());
    }

    @ApplicationModuleListener
    void on(BookingCancelled event) {
        hostEarnings.bookingSettled(event.bookingId(), event.occurredAt());
    }
}
