package com.carsharing.reviews.domain.exception;

import com.carsharing.reviews.domain.model.BookingId;
import com.carsharing.shared.domain.NotFoundException;

/**
 * The trip has no reviews: there is no such booking, it did not end (cancelled, declined, still running), or it ended
 * before Reviews existed and its review period is already over.
 */
public class TripReviewNotFoundException extends NotFoundException {

    public TripReviewNotFoundException(BookingId bookingId) {
        super("Trip review", bookingId);
    }
}
