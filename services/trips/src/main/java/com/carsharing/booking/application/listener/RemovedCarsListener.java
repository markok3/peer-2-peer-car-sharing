package com.carsharing.booking.application.listener;

import com.carsharing.booking.application.service.IRemovedCarService;
import com.carsharing.booking.domain.model.ListingId;
import com.carsharing.listing.events.ListingDelisted;
import com.carsharing.listing.events.ListingRemoved;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * A car left the platform (car removal v1): its upcoming confirmed trips are cancelled, one booking per transaction,
 * and the renters get everything back (Payments, on {@code BookingCancelled}); Notifications emails both sides and
 * Messaging posts a notice. The host delisting the car cancels them as the host's cancellations; our team removing it
 * cancels them by our team ({@code LISTING_REMOVED}). A car delisted because its host's account ended is left to the
 * account's own events. Closing the calendar is {@link ListingEventsListener}'s. A redelivered event finds nothing
 * left to cancel.
 */
@Component("bookingRemovedCarsListener")
@RequiredArgsConstructor
public class RemovedCarsListener {

    private final IRemovedCarService removedCars;

    @ApplicationModuleListener
    void on(ListingDelisted event) {
        if (!event.byHost()) {
            return;
        }
        Instant now = Instant.now();
        removedCars.upcomingTripsOf(new ListingId(event.listingId()))
                .forEach(id -> removedCars.cancelBecauseCarDelisted(id, now));
    }

    @ApplicationModuleListener
    void on(ListingRemoved event) {
        Instant now = Instant.now();
        removedCars.upcomingTripsOf(new ListingId(event.listingId()))
                .forEach(id -> removedCars.cancelBecauseCarRemoved(id, event.removedBy(), now));
    }
}
