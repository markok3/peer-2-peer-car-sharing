package com.carsharing.reviews.domain.repository;

import com.carsharing.reviews.domain.enums.TripReviewStatus;
import com.carsharing.reviews.domain.model.BookingId;
import com.carsharing.reviews.domain.model.HostId;
import com.carsharing.reviews.domain.model.ListingId;
import com.carsharing.reviews.domain.model.RenterId;
import com.carsharing.reviews.domain.model.TripReview;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.repository.Repository;

/**
 * Trip reviews are never deleted: a removed review is a state change ({@code Removal}).
 * <p>
 * Spring Data repository of the {@link TripReview} aggregate. Saving publishes its domain events. Lists read only
 * reviews that are shown right now ({@code carReviewShown}, {@code renterReviewShown}).
 */
public interface TripReviewRepository extends Repository<TripReview, BookingId>, ReviewRatings {

    TripReview save(TripReview review);

    Optional<TripReview> findById(BookingId bookingId);

    boolean existsById(BookingId bookingId);

    /** The renters' public reviews of a car, newest first (sort in the pageable). */
    Slice<TripReview> findByListingIdAndCarReviewShownTrue(ListingId listingId, Pageable pageable);

    /** The renters' public reviews of all of a host's cars, newest first (sort in the pageable). */
    Slice<TripReview> findByHostIdAndCarReviewShownTrue(HostId hostId, Pageable pageable);

    /** The hosts' shown reviews of a renter, newest first. */
    List<TripReview> findTop50ByRenterIdAndRenterReviewShownTrueOrderByPublishedAtDesc(RenterId renterId);

    List<TripReview> findByRenterIdAndStatus(RenterId renterId, TripReviewStatus status);

    List<TripReview> findByHostIdAndStatus(HostId hostId, TripReviewStatus status);

    /** Open review periods that have ended and wait to be closed. */
    List<TripReview> findByStatusAndClosesAtLessThanEqual(TripReviewStatus status, Instant now);
}
