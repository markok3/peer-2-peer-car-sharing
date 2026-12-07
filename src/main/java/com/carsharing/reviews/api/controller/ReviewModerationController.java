package com.carsharing.reviews.api.controller;

import com.carsharing.reviews.application.dto.RemoveReviewRequest;
import com.carsharing.reviews.application.service.ITripReviewService;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP only. Staff take a published review down with a reason (STAFF only, {@code /api/v1/admin/**}). A state change:
 * the review stays stored and leaves every rating.
 */
@RestController
@RequestMapping("/api/v1/admin/trip-reviews")
@RequiredArgsConstructor
public class ReviewModerationController {

    private final ITripReviewService tripReviewService;

    @PostMapping("/{bookingId}/car-review/removal")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeCarReview(@PathVariable UUID bookingId, @Valid @RequestBody RemoveReviewRequest request) {
        tripReviewService.removeCarReview(bookingId, request);
    }

    @PostMapping("/{bookingId}/renter-review/removal")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeRenterReview(@PathVariable UUID bookingId, @Valid @RequestBody RemoveReviewRequest request) {
        tripReviewService.removeRenterReview(bookingId, request);
    }
}
