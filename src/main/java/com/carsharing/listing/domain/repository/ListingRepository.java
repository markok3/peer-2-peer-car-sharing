package com.carsharing.listing.domain.repository;

import com.carsharing.listing.domain.enums.ListingStatus;
import com.carsharing.listing.domain.model.HostId;
import com.carsharing.listing.domain.model.Listing;
import com.carsharing.listing.domain.model.ListingId;
import java.util.List;
import java.util.Optional;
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
}
