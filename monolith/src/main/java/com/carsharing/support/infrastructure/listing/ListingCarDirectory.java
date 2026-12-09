package com.carsharing.support.infrastructure.listing;

import com.carsharing.listing.ListedCarSnapshot;
import com.carsharing.listing.ListedCars;
import com.carsharing.support.application.port.ICarDirectory;
import com.carsharing.support.domain.model.ListedCar;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Anticorruption layer: asks Listing's open host service {@link ListedCars} (a synchronous query, one hop) and
 * translates its published language into Support's own {@link ListedCar}.
 */
@Component("supportListingCarDirectory")
@RequiredArgsConstructor
public class ListingCarDirectory implements ICarDirectory {

    private final ListedCars listedCars;

    @Override
    public Optional<ListedCar> carOf(UUID listingId) {
        return listedCars.carOnRecord(listingId).map(ListingCarDirectory::toCar);
    }

    private static ListedCar toCar(ListedCarSnapshot snapshot) {
        return new ListedCar(snapshot.listingId(), snapshot.carName(), snapshot.hostId(), snapshot.status());
    }
}
