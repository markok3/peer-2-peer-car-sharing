/**
 * Reviews: after a trip ends, the renter reviews the car and its host, and the host reviews the renter. Both reviews
 * stay hidden until both are written or the review period ends (double-blind), then they are published together and
 * the reviewed side may reply once. Published reviews give each car (and host) and each renter a rating.
 * <p>
 * Its own bounded context (docs/reviews/reviews-v1-plan.md): a review outlives the trip, has its own lifecycle and
 * rules (the period, the blind reveal, replies, removal by staff) and is read where Booking is not (car pages, renter
 * profiles). Downstream of Booking: {@code BookingCompleted} opens a trip's {@code TripReview}; trips that ended before
 * this module existed are opened on first use from Reviews' own copy of the trip ({@code BookedTrip}, filled from
 * Booking's events, migration step 6), so Reviews never asks Booking. Names of the people come from Reviews' own copy, filled
 * from Renters' and Hosts' contact snapshot events (migration step 0b). Own schema {@code reviews}; publishes
 * {@code CarReviewSubmitted},
 * {@code RenterReviewSubmitted}, {@code TripReviewsPublished}, {@code CarReviewRemoved} and
 * {@code RenterReviewRemoved}. Only Notifications listens to them.
 */
@ApplicationModule(
        displayName = "Reviews",
        allowedDependencies = {"shared", "booking :: events", "renters :: events", "hosts :: events"}
)
package com.carsharing.reviews;

import org.springframework.modulith.ApplicationModule;
