/**
 * Favourites: the cars a renter saved with the heart, to come back to later (like a wish list). Only renters have
 * favourites; a renter can save any car that is listed right now and remove it again at any time.
 * <p>
 * Downstream of Listing: keeps a local copy of each listed car as a card shows it ({@code Car}: name, cover thumbnail,
 * city, daily price, and whether it is still listed), filled and kept up to date from {@code listing :: events}. Cars
 * listed before this module existed are copied the first time a renter saves one, by asking Listing's open host service
 * {@link com.carsharing.listing.ListedCars} (a synchronous query, one hop) through the anticorruption layer
 * {@code infrastructure.listing.ListingCarDirectory}. Own schema {@code favourites}; publishes {@code CarFavourited} and
 * {@code CarUnfavourited}. Nothing depends on this module.
 */
@ApplicationModule(
        displayName = "Favourites",
        allowedDependencies = {"shared", "listing", "listing :: events"}
)
package com.carsharing.favourites;

import org.springframework.modulith.ApplicationModule;
