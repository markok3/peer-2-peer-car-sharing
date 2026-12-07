package com.carsharing.reviews.application.service.impl;

import com.carsharing.reviews.application.config.ReviewProperties;
import com.carsharing.reviews.application.dto.RemoveReviewRequest;
import com.carsharing.reviews.application.dto.ReplyRequest;
import com.carsharing.reviews.application.dto.ReviewToWriteResponse;
import com.carsharing.reviews.application.dto.TripReviewResponse;
import com.carsharing.reviews.application.dto.WriteCarReviewRequest;
import com.carsharing.reviews.application.dto.WriteRenterReviewRequest;
import com.carsharing.reviews.application.mapper.TripReviewDtoMapper;
import com.carsharing.reviews.application.port.IReviewerDirectory;
import com.carsharing.reviews.application.port.ITripDirectory;
import com.carsharing.reviews.application.service.ITripReviewService;
import com.carsharing.reviews.domain.enums.Party;
import com.carsharing.reviews.domain.enums.TripReviewStatus;
import com.carsharing.reviews.domain.exception.TripReviewNotFoundException;
import com.carsharing.reviews.domain.model.BookingId;
import com.carsharing.reviews.domain.model.Trip;
import com.carsharing.reviews.domain.model.TripReview;
import com.carsharing.reviews.domain.repository.TripReviewRepository;
import com.carsharing.shared.domain.ForbiddenOperationException;
import com.carsharing.shared.security.AuthenticatedUser;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use cases of a trip's reviews (see {@link ITripReviewService}). Orchestrates; the rules (who may write, the period,
 * the double-blind reveal, replies, removal) live in {@link TripReview}.
 * <p>
 * A trip that ended before Reviews existed has no {@code TripReview} yet: on first use it is opened from Booking's
 * answer (through {@link ITripDirectory}), with the period counted from the end of its return day, but only while that
 * period is still running.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class TripReviewServiceImpl implements ITripReviewService {

    private final TripReviewRepository reviews;
    private final ITripDirectory tripDirectory;
    private final IReviewerDirectory reviewerDirectory;
    private final TripReviewDtoMapper mapper;
    private final ReviewProperties properties;
    private final Clock clock;

    @Override
    public TripReviewResponse tripReview(AuthenticatedUser viewer, UUID bookingId) {
        Party party = partyOf(viewer);
        TripReview review = reviewOf(mapper.toBookingId(bookingId));
        review.ensureParticipant(party, viewer.id());
        return mapper.toResponse(review, party, clock.instant());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReviewToWriteResponse> reviewsToWrite(AuthenticatedUser viewer) {
        Party party = partyOf(viewer);
        Instant now = clock.instant();
        List<TripReview> open = party == Party.RENTER
                ? reviews.findByRenterIdAndStatus(mapper.toRenterId(viewer.id()), TripReviewStatus.OPEN)
                : reviews.findByHostIdAndStatus(mapper.toHostId(viewer.id()), TripReviewStatus.OPEN);
        return open.stream()
                .filter(review -> review.awaitsReviewFrom(party, now))
                .sorted(Comparator.comparing(TripReview::getClosesAt))
                .map(review -> mapper.toWrite(review, party))
                .toList();
    }

    @Override
    public TripReviewResponse writeCarReview(UUID renter, UUID bookingId, WriteCarReviewRequest request) {
        TripReview review = reviewOf(mapper.toBookingId(bookingId));
        Instant now = clock.instant();
        review.writeCarReview(mapper.toRenterId(renter), mapper.toCarReview(request, now), now);
        return mapper.toResponse(reviews.save(review), Party.RENTER, now);
    }

    @Override
    public TripReviewResponse writeRenterReview(UUID host, UUID bookingId, WriteRenterReviewRequest request) {
        TripReview review = reviewOf(mapper.toBookingId(bookingId));
        Instant now = clock.instant();
        review.writeRenterReview(mapper.toHostId(host), mapper.toRenterReview(request, now), now);
        return mapper.toResponse(reviews.save(review), Party.HOST, now);
    }

    @Override
    public TripReviewResponse replyToCarReview(UUID host, UUID bookingId, ReplyRequest request) {
        TripReview review = existing(mapper.toBookingId(bookingId));
        Instant now = clock.instant();
        review.replyToCarReview(mapper.toHostId(host), request.text(), now);
        return mapper.toResponse(reviews.save(review), Party.HOST, now);
    }

    @Override
    public void removeCarReview(UUID bookingId, RemoveReviewRequest request) {
        TripReview review = existing(mapper.toBookingId(bookingId));
        review.removeCarReview(mapper.toRemovalReason(request.reason()), request.note(), clock.instant());
        reviews.save(review);
    }

    @Override
    public void removeRenterReview(UUID bookingId, RemoveReviewRequest request) {
        TripReview review = existing(mapper.toBookingId(bookingId));
        review.removeRenterReview(mapper.toRemovalReason(request.reason()), request.note(), clock.instant());
        reviews.save(review);
    }

    private TripReview existing(BookingId bookingId) {
        return reviews.findById(bookingId).orElseThrow(() -> new TripReviewNotFoundException(bookingId));
    }

    /** The trip's reviews, opened now for a trip that ended before Reviews existed and is still within the period. */
    private TripReview reviewOf(BookingId bookingId) {
        return reviews.findById(bookingId)
                .or(() -> openLate(bookingId))
                .orElseThrow(() -> new TripReviewNotFoundException(bookingId));
    }

    private Optional<TripReview> openLate(BookingId bookingId) {
        Instant now = clock.instant();
        return tripDirectory.tripOf(bookingId)
                .filter(Trip::ended)
                .map(trip -> TripReview.open(trip.bookingId(), trip.listingId(), trip.renterId(), trip.hostId(),
                        trip.carName(),
                        reviewerDirectory.renterName(trip.renterId().value()).orElse("A renter"),
                        reviewerDirectory.hostName(trip.hostId().value()).orElse("The host"),
                        trip.endDate(),
                        trip.endDate().plusDays(1).atStartOfDay(properties.zone()).toInstant()
                                .plus(properties.period())))
                .filter(review -> review.isOpenAt(now))
                .map(reviews::save);
    }

    private static Party partyOf(AuthenticatedUser user) {
        return switch (user.kind()) {
            case RENTER -> Party.RENTER;
            case HOST -> Party.HOST;
            case STAFF -> throw new ForbiddenOperationException("Trip reviews are for the trip's renter and host");
        };
    }
}
