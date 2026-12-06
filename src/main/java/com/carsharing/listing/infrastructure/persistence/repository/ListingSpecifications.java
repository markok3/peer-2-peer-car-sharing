package com.carsharing.listing.infrastructure.persistence.repository;

import com.carsharing.listing.domain.model.ListingStatus;
import com.carsharing.listing.domain.repository.ListingSearchCriteria;
import com.carsharing.listing.infrastructure.persistence.entity.ListingJpaEntity;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;

/**
 * Translates search criteria into a JPA query. Null filters are skipped.
 */
final class ListingSpecifications {

    private ListingSpecifications() {
    }

    static Specification<ListingJpaEntity> matching(ListingSearchCriteria c) {
        List<Specification<ListingJpaEntity>> specs = new ArrayList<>();
        specs.add((root, query, cb) -> cb.equal(root.get("status"), ListingStatus.ACTIVE));
        specs.add((root, query, cb) -> cb.between(root.get("latitude"), c.minLatitude(), c.maxLatitude()));
        specs.add((root, query, cb) -> cb.between(root.get("longitude"), c.minLongitude(), c.maxLongitude()));
        if (c.bodyType() != null) {
            specs.add((root, query, cb) -> cb.equal(root.get("bodyType"), c.bodyType()));
        }
        if (c.transmission() != null) {
            specs.add((root, query, cb) -> cb.equal(root.get("transmission"), c.transmission()));
        }
        if (c.fuelType() != null) {
            specs.add((root, query, cb) -> cb.equal(root.get("fuelType"), c.fuelType()));
        }
        if (c.minSeats() != null) {
            specs.add((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("seats"), c.minSeats()));
        }
        if (c.maxDailyPrice() != null) {
            specs.add((root, query, cb) -> cb.lessThanOrEqualTo(root.get("dailyPriceAmount"), c.maxDailyPrice()));
        }
        return Specification.allOf(specs);
    }
}
