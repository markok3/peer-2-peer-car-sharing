package com.carsharing.booking.application.listener;

import com.carsharing.booking.application.service.IBookingRequestService;
import com.carsharing.booking.domain.model.ListingId;
import com.carsharing.booking.events.BookingConfirmed;
import com.carsharing.booking.events.DatesBlocked;
import com.carsharing.shared.domain.DateRange;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Booking's own reactions to its events: once dates are taken (a trip confirmed, or blocked by the host), the open
 * requests for them are declined.
 * Requests hold no dates, so several renters may ask for the same days; the host accepting one ends the others.
 */
@Component
@RequiredArgsConstructor
public class BookingRequestsListener {

    private final IBookingRequestService requestService;

    @ApplicationModuleListener
    void on(BookingConfirmed event) {
        declineOverlapping(new ListingId(event.listingId()), DateRange.of(event.startDate(), event.endDate()));
    }

    @ApplicationModuleListener
    void on(DatesBlocked event) {
        declineOverlapping(new ListingId(event.listingId()), DateRange.of(event.startDate(), event.endDate()));
    }

    private void declineOverlapping(ListingId listingId, DateRange period) {
        requestService.requestsOverlapping(listingId, period).forEach(requestService::declineBecauseDatesTaken);
    }
}
