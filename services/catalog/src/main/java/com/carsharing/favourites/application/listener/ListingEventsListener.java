package com.carsharing.favourites.application.listener;

import com.carsharing.favourites.application.service.ICarService;
import com.carsharing.favourites.domain.model.CarDetails;
import com.carsharing.favourites.domain.model.ListingId;
import com.carsharing.listing.events.CarListed;
import com.carsharing.listing.events.ListingDelisted;
import com.carsharing.listing.events.ListingPaused;
import com.carsharing.listing.events.ListingPriceChanged;
import com.carsharing.listing.events.ListingSummaryChanged;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Reacts to Listing events: keeps Favourites' copy of each listed car (name, cover thumbnail, city, daily price) and
 * marks saved cars that are paused or delisted, so the Favourites page can show them as not available. Booking terms
 * are of no interest here.
 */
@Component("favouritesListingEventsListener")
@RequiredArgsConstructor
public class ListingEventsListener {

    private final ICarService carService;

    @ApplicationModuleListener
    void on(CarListed event) {
        carService.carListed(new ListingId(event.listingId()),
                new CarDetails(event.carName(), event.thumbnailUrl(), event.city()), event.dailyPrice());
    }

    @ApplicationModuleListener
    void on(ListingSummaryChanged event) {
        carService.detailsChanged(new ListingId(event.listingId()),
                new CarDetails(event.carName(), event.thumbnailUrl(), event.city()));
    }

    @ApplicationModuleListener
    void on(ListingPriceChanged event) {
        carService.priceChanged(new ListingId(event.listingId()), event.dailyPrice());
    }

    @ApplicationModuleListener
    void on(ListingPaused event) {
        carService.carPaused(new ListingId(event.listingId()));
    }

    @ApplicationModuleListener
    void on(ListingDelisted event) {
        carService.carDelisted(new ListingId(event.listingId()));
    }
}
