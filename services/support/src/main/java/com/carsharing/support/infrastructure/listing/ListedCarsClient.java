package com.carsharing.support.infrastructure.listing;

import java.util.UUID;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/**
 * Listing's open host service {@code listing.ListedCars} over HTTP (migration step 7): the owner's
 * {@code /internal/v1/listed-cars} endpoint, never routed by the gateway. Base URL, timeouts and the service token come
 * from the {@code listing} HTTP service group ({@link ListingClientConfig}).
 */
@HttpExchange("/internal/v1/listed-cars")
public interface ListedCarsClient {

    /** The listing in whatever status; 404 when there is no such listing. */
    @GetExchange("/{listingId}")
    ListedCarResource carOnRecord(@PathVariable UUID listingId);

    /**
     * The part of Listing's published language ({@code ListedCarSnapshot}) Support reads; other fields are ignored,
     * so Listing may add fields freely.
     */
    record ListedCarResource(UUID listingId, String carName, UUID hostId, String status) {
    }
}
