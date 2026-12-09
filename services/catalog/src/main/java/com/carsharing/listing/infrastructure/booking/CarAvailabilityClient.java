package com.carsharing.listing.infrastructure.booking;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Set;
import java.util.UUID;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

/**
 * Booking's answer to Listing's port {@code ListingAvailability} over HTTP (migration step 9, D2): Booking's
 * {@code POST /internal/v1/car-availability}, one batched question per search. Only the fields Listing reads.
 */
@HttpExchange("/internal/v1/car-availability")
public interface CarAvailabilityClient {

    @PostExchange
    UnavailableCars unavailable(@RequestBody Question question);

    record Question(Collection<UUID> listingIds, LocalDate startDate, LocalDate endDate) {
    }

    record UnavailableCars(Set<UUID> unavailableListingIds) {
    }
}
