package com.carsharing.listing.domain.repository;

import java.util.List;

/**
 * Repository fragment of {@link ListingRepository}: counts listings per city in the database. Implemented in
 * {@code listing.infrastructure.persistence.ListingCityCountsImpl} (a Spring Data custom fragment), so that no JPA
 * query lives in the domain.
 */
public interface ListingCityCounts {

    /**
     * Active listings matching the criteria, grouped by city (without case and surrounding spaces), most listings
     * first, then by city; at most {@code limit} cities.
     */
    List<CityCount> countActiveByCity(ListingBrowseCriteria criteria, int limit);
}
