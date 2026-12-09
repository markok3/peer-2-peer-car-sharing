package com.carsharing.favourites.domain.exception;

import com.carsharing.favourites.domain.model.ListingId;
import com.carsharing.shared.domain.NotFoundException;

/**
 * Neither Favourites nor Listing knows a live car with this listing id.
 */
public class CarNotFoundException extends NotFoundException {

    public CarNotFoundException(ListingId listingId) {
        super("Car", listingId);
    }
}
