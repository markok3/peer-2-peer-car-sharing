package com.carsharing.reviews.application.service;

import com.carsharing.reviews.application.dto.RemoveReviewRequest;
import com.carsharing.reviews.application.dto.ReplyRequest;
import com.carsharing.reviews.application.dto.ReviewToWriteResponse;
import com.carsharing.reviews.application.dto.TripReviewResponse;
import com.carsharing.reviews.application.dto.WriteCarReviewRequest;
import com.carsharing.reviews.application.dto.WriteRenterReviewRequest;
import com.carsharing.shared.security.AuthenticatedUser;
import java.util.List;
import java.util.UUID;

/** Use cases of a trip's reviews: reading them as one side, writing, replying, and staff removing a review. */
public interface ITripReviewService {

    /**
     * The trip's reviews as the caller (its renter or host) may see them. A trip that ended before Reviews existed gets
     * its review period on first use, if it is still within the period.
     */
    TripReviewResponse tripReview(AuthenticatedUser viewer, UUID bookingId);

    /** Trips the caller (a renter or a host) has not reviewed yet and still can, the soonest to close first. */
    List<ReviewToWriteResponse> reviewsToWrite(AuthenticatedUser viewer);

    TripReviewResponse writeCarReview(UUID renter, UUID bookingId, WriteCarReviewRequest request);

    TripReviewResponse writeRenterReview(UUID host, UUID bookingId, WriteRenterReviewRequest request);

    TripReviewResponse replyToCarReview(UUID host, UUID bookingId, ReplyRequest request);

    /** Staff take the renter's review of the trip down. */
    void removeCarReview(UUID bookingId, RemoveReviewRequest request);

    /** Staff take the host's review of the renter down. */
    void removeRenterReview(UUID bookingId, RemoveReviewRequest request);
}
