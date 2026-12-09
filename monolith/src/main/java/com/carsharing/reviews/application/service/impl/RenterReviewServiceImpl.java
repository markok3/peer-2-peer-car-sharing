package com.carsharing.reviews.application.service.impl;

import com.carsharing.reviews.application.dto.RenterReviewsResponse;
import com.carsharing.reviews.application.mapper.TripReviewDtoMapper;
import com.carsharing.reviews.application.port.ITripDirectory;
import com.carsharing.reviews.application.service.IRenterReviewService;
import com.carsharing.reviews.domain.exception.TripNotFoundException;
import com.carsharing.reviews.domain.model.BookingId;
import com.carsharing.reviews.domain.model.RenterId;
import com.carsharing.reviews.domain.model.Trip;
import com.carsharing.reviews.domain.repository.TripReviewRepository;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * What hosts said about a renter (see {@link IRenterReviewService}). A host reads it only for a renter who asked to
 * book, or booked, one of their cars: the booking is asked from Booking and {@link Trip#ensureHostedBy} decides.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class RenterReviewServiceImpl implements IRenterReviewService {

    private final TripReviewRepository reviews;
    private final ITripDirectory tripDirectory;
    private final TripReviewDtoMapper mapper;

    @Override
    public RenterReviewsResponse renterOfBooking(UUID host, UUID bookingId) {
        BookingId booking = mapper.toBookingId(bookingId);
        Trip trip = tripDirectory.tripOf(booking).orElseThrow(() -> new TripNotFoundException(booking));
        trip.ensureHostedBy(mapper.toHostId(host));
        return reviewsOf(trip.renterId());
    }

    @Override
    public RenterReviewsResponse mine(UUID renter) {
        return reviewsOf(mapper.toRenterId(renter));
    }

    private RenterReviewsResponse reviewsOf(RenterId renterId) {
        return mapper.toRenterReviews(renterId, reviews.renterRatingsOf(renterId),
                reviews.findTop50ByRenterIdAndRenterReviewShownTrueOrderByPublishedAtDesc(renterId));
    }
}
