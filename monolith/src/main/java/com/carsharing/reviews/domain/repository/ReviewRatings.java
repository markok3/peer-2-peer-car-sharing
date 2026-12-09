package com.carsharing.reviews.domain.repository;

import com.carsharing.reviews.domain.model.HostId;
import com.carsharing.reviews.domain.model.ListingId;
import com.carsharing.reviews.domain.model.RenterId;

/**
 * Repository fragment of {@link TripReviewRepository}: averages of the reviews shown right now, computed in the
 * database. Implemented in {@code reviews.infrastructure.persistence.ReviewRatingsImpl} (a Spring Data custom
 * fragment), so that no JPA query lives in the domain.
 */
public interface ReviewRatings {

    /** The renters' shown reviews of one car. */
    CarRatings carRatingsOf(ListingId listingId);

    /** The renters' shown reviews of all of a host's cars. */
    CarRatings hostRatingsOf(HostId hostId);

    /** The hosts' shown reviews of one renter. */
    RenterRatings renterRatingsOf(RenterId renterId);
}
