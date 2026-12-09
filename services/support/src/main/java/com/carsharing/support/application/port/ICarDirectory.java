package com.carsharing.support.application.port;

import com.carsharing.support.domain.model.ListedCar;
import java.util.Optional;
import java.util.UUID;

/**
 * Support's own port to the cars cases are about (support v6): a car as Listing reports it now. Implemented by the
 * anticorruption layer {@code infrastructure.listing.HttpCarDirectory}, the only class that talks to Listing (over
 * HTTP since migration step 7). Throws {@code ServiceUnavailableException} (503) when Listing does not answer.
 */
public interface ICarDirectory {

    /** The car in whatever status; empty when Listing knows no such listing. */
    Optional<ListedCar> carOf(UUID listingId);
}
