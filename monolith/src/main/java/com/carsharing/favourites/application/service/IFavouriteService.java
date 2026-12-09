package com.carsharing.favourites.application.service;

import com.carsharing.favourites.application.dto.FavouriteResponse;
import java.util.List;
import java.util.UUID;

/**
 * Use cases of a renter's favourites. {@code renter} is the acting renter (the token's {@code sub}).
 */
public interface IFavouriteService {

    /** The renter's saved cars, the one saved last first, with paused and delisted cars marked. */
    List<FavouriteResponse> favouritesOf(UUID renter);

    /** Only the listing ids of the renter's saved cars, to fill in the hearts on search results and car pages. */
    List<UUID> savedListingIds(UUID renter);

    /** Saves a listed car (again). Idempotent. */
    FavouriteResponse save(UUID renter, UUID listingId);

    /** Removes a car from the renter's favourites. Idempotent; removing a car that was never saved does nothing. */
    void remove(UUID renter, UUID listingId);
}
