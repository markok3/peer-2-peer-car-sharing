package com.carsharing.reviews.application.service.impl;

import com.carsharing.reviews.application.config.ReviewProperties;
import com.carsharing.reviews.application.port.IReviewerDirectory;
import com.carsharing.reviews.application.port.ITripDirectory;
import com.carsharing.reviews.application.service.IReviewPeriodService;
import com.carsharing.reviews.domain.enums.TripReviewStatus;
import com.carsharing.reviews.domain.model.BookingId;
import com.carsharing.reviews.domain.model.HostId;
import com.carsharing.reviews.domain.model.ListingId;
import com.carsharing.reviews.domain.model.RenterId;
import com.carsharing.reviews.domain.model.Trip;
import com.carsharing.reviews.domain.model.TripReview;
import com.carsharing.reviews.domain.repository.TripReviewRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Opens a trip's review period when the trip ends and closes it when the period is over (see
 * {@link IReviewPeriodService}). The rules live in {@link TripReview}.
 */
@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class ReviewPeriodServiceImpl implements IReviewPeriodService {

    private final TripReviewRepository reviews;
    private final ITripDirectory tripDirectory;
    private final IReviewerDirectory reviewerDirectory;
    private final ReviewProperties properties;

    @Override
    public void tripEnded(BookingId bookingId, ListingId listingId, RenterId renterId, HostId hostId, String carName,
                          Instant endedAt) {
        if (reviews.existsById(bookingId)) {
            return; // redelivered event, or opened on first use already
        }
        if (Objects.isNull(hostId)) {
            Optional<Trip> trip = tripDirectory.tripOf(bookingId);
            if (trip.isEmpty()) {
                log.warn("Booking {} ended but Booking doesn't know it; no review period opened", bookingId);
                return;
            }
            hostId = trip.get().hostId();
            carName = Objects.requireNonNullElse(carName, trip.get().carName());
        }
        LocalDate endedOn = LocalDate.ofInstant(endedAt, properties.zone());
        reviews.save(TripReview.open(bookingId, listingId, renterId, hostId, carName,
                renterName(renterId), hostName(hostId), endedOn, endedAt.plus(properties.period())));
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookingId> endedPeriods(Instant now) {
        return reviews.findByStatusAndClosesAtLessThanEqual(TripReviewStatus.OPEN, now).stream()
                .map(TripReview::getBookingId)
                .toList();
    }

    @Override
    public void closePeriod(BookingId bookingId, Instant now) {
        reviews.findById(bookingId).ifPresent(review -> {
            review.closePeriod(now);
            reviews.save(review);
        });
    }

    private String renterName(RenterId renterId) {
        return reviewerDirectory.renterName(renterId.value()).orElse("A renter");
    }

    private String hostName(HostId hostId) {
        return reviewerDirectory.hostName(hostId.value()).orElse("The host");
    }
}
