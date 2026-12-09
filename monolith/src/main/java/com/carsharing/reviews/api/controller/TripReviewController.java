package com.carsharing.reviews.api.controller;

import com.carsharing.reviews.application.dto.ReplyRequest;
import com.carsharing.reviews.application.dto.ReviewToWriteResponse;
import com.carsharing.reviews.application.dto.TripReviewResponse;
import com.carsharing.reviews.application.dto.WriteCarReviewRequest;
import com.carsharing.reviews.application.dto.WriteRenterReviewRequest;
import com.carsharing.reviews.application.service.ITripReviewService;
import com.carsharing.shared.security.AuthenticatedUser;
import com.carsharing.shared.security.CurrentAccount;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP only. A trip's reviews, addressed by the booking id. Renters and hosts may call it ({@code SecurityConfig});
 * {@code TripReview} decides whether the caller takes part in the trip and what they may see. Writing is a
 * {@code PUT}: the same review can be saved again until the reviews are published.
 */
@RestController
@RequestMapping("/api/v1/trip-reviews")
@RequiredArgsConstructor
public class TripReviewController {

    private final ITripReviewService tripReviewService;

    /** Trips the caller has not reviewed yet and still can, the soonest to close first. */
    @GetMapping("/to-write")
    public List<ReviewToWriteResponse> toWrite(@CurrentAccount AuthenticatedUser user) {
        return tripReviewService.reviewsToWrite(user);
    }

    @GetMapping("/{bookingId}")
    public TripReviewResponse get(@CurrentAccount AuthenticatedUser user, @PathVariable UUID bookingId) {
        return tripReviewService.tripReview(user, bookingId);
    }

    /** The renter reviews the car and its host (RENTER only). */
    @PutMapping("/{bookingId}/car-review")
    public TripReviewResponse writeCarReview(@CurrentAccount UUID renter, @PathVariable UUID bookingId,
                                             @Valid @RequestBody WriteCarReviewRequest request) {
        return tripReviewService.writeCarReview(renter, bookingId, request);
    }

    /** The host reviews the renter (HOST only). */
    @PutMapping("/{bookingId}/renter-review")
    public TripReviewResponse writeRenterReview(@CurrentAccount UUID host, @PathVariable UUID bookingId,
                                                @Valid @RequestBody WriteRenterReviewRequest request) {
        return tripReviewService.writeRenterReview(host, bookingId, request);
    }

    /** The host replies once under the renter's published review (HOST only). */
    @PutMapping("/{bookingId}/car-review/reply")
    public TripReviewResponse reply(@CurrentAccount UUID host, @PathVariable UUID bookingId,
                                    @Valid @RequestBody ReplyRequest request) {
        return tripReviewService.replyToCarReview(host, bookingId, request);
    }
}
