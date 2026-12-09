package com.carsharing.listing.domain.exception;

import com.carsharing.listing.domain.model.ListingId;
import com.carsharing.shared.domain.NotFoundException;

public class ListingNotFoundException extends NotFoundException {

    public ListingNotFoundException(ListingId id) {
        super("Listing", id);
    }
}
