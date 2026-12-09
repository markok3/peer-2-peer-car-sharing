package com.carsharing.reviews.application.service;

import com.carsharing.reviews.application.dto.RenterReviewsResponse;
import java.util.UUID;

/** What hosts said about a renter. */
public interface IRenterReviewService {

    /** The renter of this booking, for its host only (a request or a trip with them). */
    RenterReviewsResponse renterOfBooking(UUID host, UUID bookingId);

    /** What hosts said about the calling renter. */
    RenterReviewsResponse mine(UUID renter);
}
