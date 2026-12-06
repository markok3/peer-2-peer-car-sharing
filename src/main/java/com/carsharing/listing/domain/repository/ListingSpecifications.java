package com.carsharing.listing.domain.repository;

import com.carsharing.listing.domain.model.Listing;
import com.carsharing.listing.domain.model.ListingStatus;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;

/**
 * Translates search criteria into a query on the {@link Listing} aggregate. Null filters are skipped.
 * Paths follow the aggregate's embedded value objects (for example {@code location.latitude}).
 */
final class ListingSpecifications {

    private ListingSpecifications() {
    }

    static Specification<Listing> matching(ListingSearchCriteria c) {
        List<Specification<Listing>> specs = new ArrayList<>();
        specs.add((root, query, cb) -> cb.equal(root.get("status"), ListingStatus.ACTIVE));
        specs.add((root, query, cb) -> cb.between(root.get("location").get("latitude"),
                c.minLatitude(), c.maxLatitude()));
        specs.add((root, query, cb) -> cb.between(root.get("location").get("longitude"),
                c.minLongitude(), c.maxLongitude()));
        if (c.bodyType() != null) {
            specs.add((root, query, cb) -> cb.equal(root.get("car").get("bodyType"), c.bodyType()));
        }
        if (c.transmission() != null) {
            specs.add((root, query, cb) -> cb.equal(root.get("car").get("transmission"), c.transmission()));
        }
        if (c.fuelType() != null) {
            specs.add((root, query, cb) -> cb.equal(root.get("car").get("fuelType"), c.fuelType()));
        }
        if (c.minSeats() != null) {
            specs.add((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("car").get("seats"), c.minSeats()));
        }
        if (c.maxDailyPrice() != null) {
            specs.add((root, query, cb) -> cb.lessThanOrEqualTo(root.get("dailyPrice").get("amount"),
                    c.maxDailyPrice()));
        }
        return Specification.allOf(specs);
    }
}
