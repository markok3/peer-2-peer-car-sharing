package com.carsharing.listing.domain.repository;

import com.carsharing.listing.domain.model.Listing;
import com.carsharing.listing.domain.enums.ListingStatus;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.springframework.data.jpa.domain.Specification;

/**
 * Translates search criteria into a query on the {@link Listing} aggregate. Null filters are skipped.
 * Paths follow the aggregate's embedded value objects (for example {@code location.latitude}, {@code specs.seats}).
 */
final class ListingSpecifications {

    private ListingSpecifications() {
    }

    static Specification<Listing> matching(ListingSearchCriteria c) {
        List<Specification<Listing>> specs = new ArrayList<>();
        specs.add((root, query, cb) -> cb.equal(root.get("status"), ListingStatus.ACTIVE));
        if (Objects.nonNull(c.minLatitude())) {
            specs.add((root, query, cb) -> cb.between(root.get("location").get("latitude"),
                    c.minLatitude(), c.maxLatitude()));
            specs.add((root, query, cb) -> cb.between(root.get("location").get("longitude"),
                    c.minLongitude(), c.maxLongitude()));
        }
        if (Objects.nonNull(c.deliversToAnyOf()) && !c.deliversToAnyOf().isEmpty()) {
            specs.add((root, query, cb) -> cb.or(c.deliversToAnyOf().stream()
                    .map(airport -> cb.like(root.get("deliveryAirportCodes"), "%," + airport.name() + ",%"))
                    .toArray(jakarta.persistence.criteria.Predicate[]::new)));
        }
        if (c.offersAddressDelivery()) {
            specs.add((root, query, cb) -> cb.isNotNull(root.get("delivery").get("radiusKm")));
        }
        if (Objects.nonNull(c.bodyType())) {
            specs.add((root, query, cb) -> cb.equal(root.get("specs").get("bodyType"), c.bodyType()));
        }
        if (Objects.nonNull(c.transmission())) {
            specs.add((root, query, cb) -> cb.equal(root.get("car").get("transmission"), c.transmission()));
        }
        if (Objects.nonNull(c.fuelType())) {
            specs.add((root, query, cb) -> cb.equal(root.get("specs").get("fuelType"), c.fuelType()));
        }
        if (Objects.nonNull(c.minSeats())) {
            specs.add((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("specs").get("seats"), c.minSeats()));
        }
        if (Objects.nonNull(c.maxDailyPrice())) {
            specs.add((root, query, cb) -> cb.lessThanOrEqualTo(root.get("dailyPrice").get("amount"),
                    c.maxDailyPrice()));
        }
        return Specification.allOf(specs);
    }

    static Specification<Listing> browsing(ListingBrowseCriteria c) {
        List<Specification<Listing>> specs = new ArrayList<>();
        specs.add((root, query, cb) -> cb.equal(root.get("status"), ListingStatus.ACTIVE));
        if (Objects.nonNull(c.city()) && !c.city().isBlank()) {
            String city = c.city().strip().toLowerCase(Locale.ROOT);
            specs.add((root, query, cb) -> cb.equal(cb.lower(cb.trim(root.get("location").<String>get("city"))), city));
        }
        if (Objects.nonNull(c.bodyTypes()) && !c.bodyTypes().isEmpty()) {
            specs.add((root, query, cb) -> root.get("specs").get("bodyType").in(c.bodyTypes()));
        }
        if (Objects.nonNull(c.fuelTypes()) && !c.fuelTypes().isEmpty()) {
            specs.add((root, query, cb) -> root.get("specs").get("fuelType").in(c.fuelTypes()));
        }
        if (Objects.nonNull(c.minSeats())) {
            specs.add((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("specs").get("seats"), c.minSeats()));
        }
        return Specification.allOf(specs);
    }
}
