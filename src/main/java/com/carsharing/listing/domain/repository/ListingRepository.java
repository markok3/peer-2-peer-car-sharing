package com.carsharing.listing.domain.repository;

import com.carsharing.listing.domain.model.HostId;
import com.carsharing.listing.domain.model.Listing;
import com.carsharing.listing.domain.model.ListingId;
import java.util.List;
import java.util.Optional;

/**
 * Listings are never deleted; they are delisted.
 */
public interface ListingRepository {

    Listing save(Listing listing);

    Optional<Listing> findById(ListingId id);

    List<Listing> findByHostId(HostId hostId);

    /**
     * Active listings inside the criteria's bounding box that match its filters.
     */
    List<Listing> searchActive(ListingSearchCriteria criteria);
}
