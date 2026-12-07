package com.carsharing.listing.domain.repository;

import com.carsharing.listing.domain.enums.ListingOrder;
import com.carsharing.listing.domain.enums.ListingStatus;
import com.carsharing.listing.domain.model.HostId;
import com.carsharing.listing.domain.model.Listing;
import com.carsharing.listing.domain.model.ListingId;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;

/**
 * Listings are never deleted; they are delisted.
 * <p>
 * Spring Data repository of the {@link Listing} aggregate. Saving publishes the listing's domain events.
 */
public interface ListingRepository extends Repository<Listing, ListingId>, JpaSpecificationExecutor<Listing> {

    Listing save(Listing listing);

    Optional<Listing> findById(ListingId id);

    List<Listing> findByHostIdOrderByCreatedAtDesc(HostId hostId);

    List<Listing> findByHostIdAndStatus(HostId hostId, ListingStatus status);

    default List<Listing> findByHostId(HostId hostId) {
        return findByHostIdOrderByCreatedAtDesc(hostId);
    }

    /**
     * Active listings inside the criteria's bounding box that match its filters.
     */
    default List<Listing> searchActive(ListingSearchCriteria criteria) {
        return findAll(ListingSpecifications.matching(criteria));
    }

    /**
     * Active listings matching the criteria, in the given order, at most {@code limit} of them.
     */
    default List<Listing> browseActive(ListingBrowseCriteria criteria, ListingOrder order, int limit) {
        Sort newest = Sort.by(Sort.Direction.DESC, "createdAt");
        Sort sort = switch (order) {
            case NEWEST -> newest;
            case LOWEST_PRICE -> Sort.by(Sort.Direction.ASC, "dailyPrice.amount").and(newest);
        };
        return findBy(ListingSpecifications.browsing(criteria), query -> query.sortBy(sort).limit(limit).all());
    }

    /**
     * All active listings matching the criteria, in no particular order.
     */
    default List<Listing> findActive(ListingBrowseCriteria criteria) {
        return findAll(ListingSpecifications.browsing(criteria));
    }
}
