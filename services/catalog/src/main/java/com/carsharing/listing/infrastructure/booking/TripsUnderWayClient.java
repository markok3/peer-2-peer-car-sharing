package com.carsharing.listing.infrastructure.booking;

import java.util.UUID;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/**
 * Booking's answer to Listing's port {@code TripsUnderWay} over HTTP (car removal v1): Booking's
 * {@code GET /internal/v1/trips-under-way/{listingId}}. Only the fields Listing reads.
 */
@HttpExchange("/internal/v1/trips-under-way")
public interface TripsUnderWayClient {

    @GetExchange("/{listingId}")
    CarTrip carTrip(@PathVariable UUID listingId);

    record CarTrip(UUID listingId, boolean tripUnderWay) {
    }
}
