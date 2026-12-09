package com.carsharing.reviews.api.controller;

import com.carsharing.reviews.application.dto.RenterReviewsResponse;
import com.carsharing.reviews.application.service.IRenterReviewService;
import com.carsharing.shared.security.CurrentAccount;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP only. What hosts said about a renter: for the host of a booking ({@code ?bookingId=}, HOST only) and for the
 * renter themselves ({@code /mine}, RENTER only); see {@code SecurityConfig}.
 */
@RestController
@RequestMapping("/api/v1/renter-reviews")
@RequiredArgsConstructor
public class RenterReviewController {

    private final IRenterReviewService renterReviewService;

    @GetMapping
    public RenterReviewsResponse renterOfBooking(@CurrentAccount UUID host, @RequestParam UUID bookingId) {
        return renterReviewService.renterOfBooking(host, bookingId);
    }

    @GetMapping("/mine")
    public RenterReviewsResponse mine(@CurrentAccount UUID renter) {
        return renterReviewService.mine(renter);
    }
}
