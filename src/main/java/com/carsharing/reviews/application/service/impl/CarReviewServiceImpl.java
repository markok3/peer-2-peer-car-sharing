package com.carsharing.reviews.application.service.impl;

import com.carsharing.reviews.application.dto.CarReviewsResponse;
import com.carsharing.reviews.application.dto.HostReviewsResponse;
import com.carsharing.reviews.application.dto.RatingSummaryResponse;
import com.carsharing.reviews.application.mapper.TripReviewDtoMapper;
import com.carsharing.reviews.application.service.ICarReviewService;
import com.carsharing.reviews.domain.enums.Party;
import com.carsharing.reviews.domain.model.HostId;
import com.carsharing.reviews.domain.model.ListingId;
import com.carsharing.reviews.domain.model.TripReview;
import com.carsharing.reviews.domain.repository.TripReviewRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Published reviews of cars and their hosts (see {@link ICarReviewService}); only reviews shown right now. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class CarReviewServiceImpl implements ICarReviewService {

    private static final int MAX_PAGE_SIZE = 50;

    private final TripReviewRepository reviews;
    private final TripReviewDtoMapper mapper;
    private final Clock clock;

    @Override
    public CarReviewsResponse carReviews(UUID listingId, int page, int size) {
        ListingId car = mapper.toListingId(listingId);
        Slice<TripReview> slice = reviews.findByListingIdAndCarReviewShownTrue(car, newestFirst(page, size));
        RatingSummaryResponse hostRating = slice.getContent().stream().findFirst()
                .map(review -> mapper.toSummary(reviews.hostRatingsOf(review.getHostId())))
                .orElse(null);
        return new CarReviewsResponse(mapper.toSummary(reviews.carRatingsOf(car)), hostRating,
                slice.map(review -> mapper.toCarReviewResponse(review, false)).getContent(), slice.getNumber(),
                slice.hasNext());
    }

    @Override
    public HostReviewsResponse hostReviews(UUID host, int page, int size) {
        HostId hostId = mapper.toHostId(host);
        Instant now = clock.instant();
        Slice<TripReview> slice = reviews.findByHostIdAndCarReviewShownTrue(hostId, newestFirst(page, size));
        return new HostReviewsResponse(mapper.toSummary(reviews.hostRatingsOf(hostId)),
                slice.map(review -> mapper.toCarReviewResponse(review, review.canReply(Party.HOST, now)))
                        .getContent(),
                slice.getNumber(), slice.hasNext());
    }

    @Override
    public RatingSummaryResponse hostRating(UUID host) {
        return mapper.toSummary(reviews.hostRatingsOf(mapper.toHostId(host)));
    }

    private static Pageable newestFirst(int page, int size) {
        return PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "publishedAt"));
    }
}
