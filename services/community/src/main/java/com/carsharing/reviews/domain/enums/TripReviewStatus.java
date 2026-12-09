package com.carsharing.reviews.domain.enums;

/** Where a trip's reviews are in their lifecycle. */
public enum TripReviewStatus {
    /** The review period is running: each side may write (and change) its review; nobody sees the other's. */
    OPEN,
    /** Both wrote, or the period ended with at least one review: the reviews are public and final. */
    PUBLISHED,
    /** The period ended and nobody wrote a review. */
    CLOSED
}
