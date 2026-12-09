package com.carsharing.listing.infrastructure.persistence;

import com.carsharing.listing.domain.model.Listing;
import com.carsharing.listing.domain.repository.CityCount;
import com.carsharing.listing.domain.repository.ListingBrowseCriteria;
import com.carsharing.listing.domain.repository.ListingCityCounts;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Root;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Spring Data custom fragment behind {@link ListingCityCounts}: one grouped query with the same filters as browsing
 * ({@link ListingBrowseCriteria#toSpecification()}). Soft-deleted listings are left out by the entity's
 * {@code @SQLRestriction}. The index {@code listings_active_city_idx} (V16) supports the grouping.
 * <p>
 * Registered for {@code ListingRepository} in {@code META-INF/spring.factories}: Spring Data only looks for fragment
 * implementations in the fragment interface's own (domain) package.
 */
@RequiredArgsConstructor
class ListingCityCountsImpl implements ListingCityCounts {

    private final EntityManager entityManager;

    @Override
    public List<CityCount> countActiveByCity(ListingBrowseCriteria criteria, int limit) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> query = cb.createTupleQuery();
        Root<Listing> listing = query.from(Listing.class);

        Expression<String> city = cb.trim(listing.get("location").<String>get("city"));
        Expression<String> spelling = cb.least(city);
        Expression<Long> count = cb.count(listing);

        query.multiselect(spelling, count)
                .where(criteria.toSpecification().toPredicate(listing, query, cb))
                .groupBy(cb.lower(city))
                .orderBy(cb.desc(count), cb.asc(spelling));

        return entityManager.createQuery(query)
                .setMaxResults(limit)
                .getResultList().stream()
                .map(row -> new CityCount(row.get(0, String.class), row.get(1, Long.class)))
                .toList();
    }
}
