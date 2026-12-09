package com.carsharing.listing;

import java.util.Optional;
import java.util.UUID;

/**
 * Open host service of Listing: a listed car as a renter sees it on a card (name, cover thumbnail, city, daily price)
 * and whether it is live. Read-only, answered from Listing's own data. Favourites asks it once, the first time a renter
 * saves a car it has no local copy of (cars listed before Favourites existed); after that Listing's events keep the copy
 * up to date. Support asks {@link #carOnRecord} for the car a case is about. In-process today; when Listing becomes its own service this becomes a REST endpoint and callers swap their
 * adapter for a REST client.
 */
public interface ListedCars {

    /** The listing as it is now; empty when there is no such listing or it never went live. */
    Optional<ListedCarSnapshot> listedCar(UUID listingId);

    /**
     * Any listing, in whatever status (support v6: a case may be about a car that never went live or was removed);
     * empty only when there is no such listing.
     */
    Optional<ListedCarSnapshot> carOnRecord(UUID listingId);
}
