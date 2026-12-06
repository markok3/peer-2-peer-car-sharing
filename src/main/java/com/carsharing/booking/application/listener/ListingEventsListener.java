package com.carsharing.booking.application.listener;

import com.carsharing.booking.application.service.ICarCalendarService;
import com.carsharing.booking.domain.model.HostId;
import com.carsharing.booking.domain.model.ListingId;
import com.carsharing.listing.events.CarListed;
import com.carsharing.listing.events.ListingDelisted;
import com.carsharing.listing.events.ListingPriceChanged;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Reacts to Listing events: opens, reprices and closes car calendars.
 */
@Component
@RequiredArgsConstructor
public class ListingEventsListener {

    private final ICarCalendarService calendarService;

    @ApplicationModuleListener
    void on(CarListed event) {
        calendarService.carListed(new ListingId(event.listingId()), new HostId(event.hostId()), event.dailyPrice());
    }

    @ApplicationModuleListener
    void on(ListingPriceChanged event) {
        calendarService.priceChanged(new ListingId(event.listingId()), event.dailyPrice());
    }

    @ApplicationModuleListener
    void on(ListingDelisted event) {
        calendarService.carDelisted(new ListingId(event.listingId()));
    }
}
