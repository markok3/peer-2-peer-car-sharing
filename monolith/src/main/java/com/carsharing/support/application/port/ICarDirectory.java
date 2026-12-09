package com.carsharing.support.application.port;

import com.carsharing.support.domain.model.ListedCar;
import java.util.Optional;
import java.util.UUID;

/**
 * Support's own port to the cars cases are about (support v6): a car as Listing reports it now. Implemented by the
 * anticorruption layer {@code infrastructure.listing.ListingCarDirectory}, the only class that talks to Listing.
 */
public interface ICarDirectory {

    /** The car in whatever status; empty when Listing knows no such listing. */
    Optional<ListedCar> carOf(UUID listingId);
}
