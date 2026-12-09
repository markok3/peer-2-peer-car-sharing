package com.carsharing.favourites.application.service;

import com.carsharing.favourites.domain.model.CarDetails;
import com.carsharing.favourites.domain.model.ListingId;
import com.carsharing.shared.domain.Money;

/**
 * Keeps Favourites' local copies of listed cars in step with Listing's events. Used by the listener only; idempotent.
 */
public interface ICarService {

    /** The car went live (first time, resumed or relisted): copied or updated. */
    void carListed(ListingId listingId, CarDetails details, Money dailyPrice);

    /** Updates a car Favourites has a copy of; ignores others (they are copied when they go live or are first saved). */
    void detailsChanged(ListingId listingId, CarDetails details);

    void priceChanged(ListingId listingId, Money dailyPrice);

    void carPaused(ListingId listingId);

    void carDelisted(ListingId listingId);
}
