package com.carsharing.reviews.application.service;

import com.carsharing.reviews.application.dto.CarReviewsResponse;
import com.carsharing.reviews.application.dto.HostReviewsResponse;
import com.carsharing.reviews.application.dto.RatingSummaryResponse;
import java.util.UUID;

/** Published reviews of cars and their hosts. */
public interface ICarReviewService {

    /** Public: a car's rating, its host's rating and one page of its reviews, newest first. */
    CarReviewsResponse carReviews(UUID listingId, int page, int size);

    /** The calling host: their rating and one page of the reviews of all their cars, newest first. */
    HostReviewsResponse hostReviews(UUID host, int page, int size);

    /** The calling host's rating over all their cars (for the host dashboard). */
    RatingSummaryResponse hostRating(UUID host);
}
