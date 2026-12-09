package com.carsharing.favourites.infrastructure.listing;

import com.carsharing.favourites.application.port.ICarDirectory;
import com.carsharing.favourites.domain.enums.CarStatus;
import com.carsharing.favourites.domain.model.CarDetails;
import com.carsharing.favourites.domain.model.ListedCar;
import com.carsharing.favourites.domain.model.ListingId;
import com.carsharing.listing.ListedCarSnapshot;
import com.carsharing.listing.ListedCars;
import com.carsharing.shared.domain.Money;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Anticorruption layer: asks Listing's open host service {@link ListedCars} (a synchronous query, one hop) and
 * translates its published language into Favourites' own {@link ListedCar}.
 */
@Component
@RequiredArgsConstructor
public class ListingCarDirectory implements ICarDirectory {

    private final ListedCars listedCars;

    @Override
    public Optional<ListedCar> carOf(ListingId listingId) {
        return listedCars.listedCar(listingId.value()).map(this::toListedCar);
    }

    private ListedCar toListedCar(ListedCarSnapshot snapshot) {
        return new ListedCar(new ListingId(snapshot.listingId()),
                new CarDetails(snapshot.carName(), snapshot.thumbnailUrl(), snapshot.city()),
                Money.of(snapshot.dailyPriceAmount(), snapshot.dailyPriceCurrency()), toStatus(snapshot.status()));
    }

    private CarStatus toStatus(String listingStatus) {
        return switch (listingStatus) {
            case "ACTIVE" -> CarStatus.LISTED;
            case "PAUSED" -> CarStatus.PAUSED;
            default -> CarStatus.DELISTED;
        };
    }
}
