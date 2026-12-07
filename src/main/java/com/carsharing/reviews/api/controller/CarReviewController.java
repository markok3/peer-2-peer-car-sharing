package com.carsharing.reviews.api.controller;

import com.carsharing.reviews.application.dto.CarReviewsResponse;
import com.carsharing.reviews.application.dto.HostReviewsResponse;
import com.carsharing.reviews.application.dto.RatingSummaryResponse;
import com.carsharing.reviews.application.service.ICarReviewService;
import com.carsharing.shared.security.CurrentAccount;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP only. Published reviews of cars: public for a car page; {@code /mine} for the calling host (HOST only,
 * {@code SecurityConfig}).
 */
@RestController
@RequestMapping("/api/v1/car-reviews")
@RequiredArgsConstructor
public class CarReviewController {

    private final ICarReviewService carReviewService;

    @GetMapping
    public CarReviewsResponse ofCar(@RequestParam UUID listingId, @RequestParam(defaultValue = "0") int page,
                                    @RequestParam(defaultValue = "6") int size) {
        return carReviewService.carReviews(listingId, page, size);
    }

    @GetMapping("/mine")
    public HostReviewsResponse mine(@CurrentAccount UUID host, @RequestParam(defaultValue = "0") int page,
                                    @RequestParam(defaultValue = "10") int size) {
        return carReviewService.hostReviews(host, page, size);
    }

    /** The calling host's rating over all their cars ({@code rating} is {@code null} below 3 reviews). */
    @GetMapping("/mine/rating")
    public RatingSummaryResponse myRating(@CurrentAccount UUID host) {
        return carReviewService.hostRating(host);
    }
}
