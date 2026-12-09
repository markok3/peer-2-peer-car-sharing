package com.carsharing.reviews.application.mapper;

import com.carsharing.reviews.application.dto.CarReviewDetailsResponse;
import com.carsharing.reviews.application.dto.CarReviewResponse;
import com.carsharing.reviews.application.dto.CategoryAverageResponse;
import com.carsharing.reviews.application.dto.RatingSummaryResponse;
import com.carsharing.reviews.application.dto.RenterReviewDetailsResponse;
import com.carsharing.reviews.application.dto.RenterReviewResponse;
import com.carsharing.reviews.application.dto.RenterReviewsResponse;
import com.carsharing.reviews.application.dto.ReplyResponse;
import com.carsharing.reviews.application.dto.ReviewToWriteResponse;
import com.carsharing.reviews.application.dto.TripReviewResponse;
import com.carsharing.reviews.application.dto.WriteCarReviewRequest;
import com.carsharing.reviews.application.dto.WriteRenterReviewRequest;
import com.carsharing.reviews.domain.enums.Party;
import com.carsharing.reviews.domain.enums.RemovalReason;
import com.carsharing.reviews.domain.model.BookingId;
import com.carsharing.reviews.domain.model.CarReview;
import com.carsharing.reviews.domain.model.HostId;
import com.carsharing.reviews.domain.model.ListingId;
import com.carsharing.reviews.domain.model.RenterId;
import com.carsharing.reviews.domain.model.RenterReview;
import com.carsharing.reviews.domain.model.TripReview;
import com.carsharing.reviews.domain.repository.CarRatings;
import com.carsharing.reviews.domain.repository.RenterRatings;
import com.carsharing.shared.domain.FieldRuleViolationException;
import com.carsharing.shared.infrastructure.config.SharedMappingConfig;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * Request DTOs to Reviews' value objects, and trip reviews to response DTOs. What each side may read is decided by
 * {@link TripReview} ({@code carReviewSeenBy}, {@code renterReviewSeenBy}); this only copies it.
 */
@Mapper(config = SharedMappingConfig.class)
public interface TripReviewDtoMapper {

    @Mapping(target = "writtenAt", source = "writtenAt")
    CarReview toCarReview(WriteCarReviewRequest request, Instant writtenAt);

    @Mapping(target = "writtenAt", source = "writtenAt")
    RenterReview toRenterReview(WriteRenterReviewRequest request, Instant writtenAt);

    @Mapping(target = "authorName", source = "authorName")
    @Mapping(target = "reply", source = "reply")
    @Mapping(target = "removed", source = "removed")
    CarReviewDetailsResponse toDetails(CarReview review, String authorName, ReplyResponse reply, boolean removed);

    @Mapping(target = "authorName", source = "authorName")
    @Mapping(target = "removed", source = "removed")
    RenterReviewDetailsResponse toDetails(RenterReview review, String authorName, boolean removed);

    /** The trip's reviews as this side may see them. */
    default TripReviewResponse toResponse(TripReview review, Party viewer, Instant now) {
        CarReviewDetailsResponse carReview = review.carReviewSeenBy(viewer)
                .map(car -> toDetails(car, review.getRenterName(), hostReply(review), review.isCarReviewRemoved()))
                .orElse(null);
        RenterReviewDetailsResponse renterReview = review.renterReviewSeenBy(viewer)
                .map(renter -> toDetails(renter, review.getHostName(), review.isRenterReviewRemoved()))
                .orElse(null);
        Party counterpart = viewer == Party.RENTER ? Party.HOST : Party.RENTER;
        return new TripReviewResponse(review.getBookingId().value(), review.getListingId().value(),
                review.getCarName(), review.getTripEndedOn(), review.getStatus().name(), review.getClosesAt(),
                review.getPublishedAt(), viewer.name(), review.counterpartNameFor(viewer), review.isOpenAt(now),
                review.hasWritten(counterpart), carReview, renterReview, review.canReply(viewer, now));
    }

    /** A trip the caller still has to review. */
    default ReviewToWriteResponse toWrite(TripReview review, Party viewer) {
        Party counterpart = viewer == Party.RENTER ? Party.HOST : Party.RENTER;
        return new ReviewToWriteResponse(review.getBookingId().value(), review.getCarName(),
                review.counterpartNameFor(viewer), review.getClosesAt(), review.hasWritten(counterpart));
    }

    /** A shown review of a car, as lists show it. */
    default CarReviewResponse toCarReviewResponse(TripReview review, boolean canReply) {
        CarReview car = review.getCarReview();
        return new CarReviewResponse(review.getBookingId().value(), review.getListingId().value(),
                review.getCarName(), car.rating(), car.comment(), review.getRenterName(), review.getTripEndedOn(),
                review.getPublishedAt(), hostReply(review), canReply);
    }

    /** A shown review of a renter. */
    default RenterReviewResponse toRenterReviewResponse(TripReview review) {
        RenterReview renter = review.getRenterReview();
        return new RenterReviewResponse(review.getBookingId().value(), renter.rating(), renter.comment(),
                review.getHostName(), review.getTripEndedOn(), review.getPublishedAt());
    }

    default ReplyResponse hostReply(TripReview review) {
        return Objects.isNull(review.getHostReply())
                ? null
                : new ReplyResponse(review.getHostReply().text(), review.getHostReply().repliedAt(),
                review.getHostName());
    }

    /** A public rating: no averages before the car (or host) has enough reviews to show one. */
    default RatingSummaryResponse toSummary(CarRatings ratings) {
        Double shown = ratings.publicRating();
        List<CategoryAverageResponse> categories = new ArrayList<>();
        if (Objects.nonNull(shown)) {
            addCategory(categories, "cleanliness", ratings.cleanliness());
            addCategory(categories, "maintenance", ratings.maintenance());
            addCategory(categories, "communication", ratings.communication());
            addCategory(categories, "convenience", ratings.convenience());
            addCategory(categories, "accuracy", ratings.accuracy());
        }
        return new RatingSummaryResponse(ratings.reviewCount(), shown, categories);
    }

    default RenterReviewsResponse toRenterReviews(RenterId renterId, RenterRatings ratings, List<TripReview> reviews) {
        List<CategoryAverageResponse> categories = new ArrayList<>();
        addCategory(categories, "communication", ratings.communication());
        addCategory(categories, "cleanliness", ratings.cleanliness());
        addCategory(categories, "rulesFollowed", ratings.rulesFollowed());
        return new RenterReviewsResponse(renterId.value(), ratings.reviewCount(), ratings.roundedRating(), categories,
                reviews.stream().map(this::toRenterReviewResponse).toList());
    }

    private static void addCategory(List<CategoryAverageResponse> categories, String name, Double average) {
        if (Objects.nonNull(average)) {
            categories.add(new CategoryAverageResponse(name, Math.round(average * 10) / 10.0));
        }
    }

    default RemovalReason toRemovalReason(String reason) {
        return Arrays.stream(RemovalReason.values())
                .filter(value -> value.name().equalsIgnoreCase(reason.strip()))
                .findFirst()
                .orElseThrow(() -> new FieldRuleViolationException("reason", "Unknown removal reason: " + reason));
    }

    default BookingId toBookingId(UUID id) {
        return new BookingId(id);
    }

    default ListingId toListingId(UUID id) {
        return new ListingId(id);
    }

    default RenterId toRenterId(UUID id) {
        return new RenterId(id);
    }

    default HostId toHostId(UUID id) {
        return new HostId(id);
    }
}
