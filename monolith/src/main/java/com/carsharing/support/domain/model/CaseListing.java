package com.carsharing.support.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.util.UUID;

/** The car a case is about, as Listing named it when the case was opened (a local copy, support v6). */
@Embeddable
public record CaseListing(UUID listingId, String carName) {

    public CaseListing {
        Guard.notNull(listingId, "listingId");
    }

    public static CaseListing of(ListedCar car) {
        return new CaseListing(car.listingId(), car.carName());
    }
}
