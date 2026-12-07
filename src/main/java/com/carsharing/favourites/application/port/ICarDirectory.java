package com.carsharing.favourites.application.port;

import com.carsharing.favourites.domain.model.ListedCar;
import com.carsharing.favourites.domain.model.ListingId;
import java.util.Optional;

/**
 * Favourites' own port to the cars renters save: a car as Listing reports it right now. Asked only the first time a
 * renter saves a car Favourites has no local copy of (cars listed before Favourites existed); Listing's events keep
 * the copy up to date after that. Implemented by the anticorruption layer {@code infrastructure.listing.ListingCarDirectory},
 * the only class that talks to Listing; when the modules are split it becomes a REST client and nothing else changes.
 */
public interface ICarDirectory {

    /** The car as it is now; empty when Listing knows no live (or once live) listing with this id. */
    Optional<ListedCar> carOf(ListingId listingId);
}
